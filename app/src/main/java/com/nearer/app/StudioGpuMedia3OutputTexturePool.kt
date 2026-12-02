package com.nearer.app

import android.opengl.GLES20
import android.opengl.GLES30
import androidx.media3.common.GlTextureInfo
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlTextureProducer
import java.util.ArrayDeque

/**
 * Bounded Media3 output producer for Studio's rendered frames.
 *
 * Copies a renderer-owned texture into a free producer-owned output slot using GPU-side
 * framebuffer copy (never CPU readback), inserts a GLsync, then publishes through the
 * Media3 listener. Slots are reusable only after releaseOutputTexture(timestamp).
 */
@UnstableApi
internal class StudioGpuMedia3OutputTexturePool(
    private val width: Int,
    private val height: Int,
    private val capacity: Int,
    private val listener: GlTextureProducer.Listener,
    private val onOutputSlotReleased: (() -> Unit)? = null
) : GlTextureProducer, StudioGpuMedia3OutputTexturePublisher {
    private data class Slot(val texture: GlTextureInfo)

    private val ownerThreadId = Thread.currentThread().id
    private val freeSlots = ArrayDeque<Slot>()
    private val inUseByTimestamp = mutableMapOf<Long, ArrayDeque<Slot>>()
    private val allSlots = mutableListOf<Slot>()
    private val sourceFramebuffer = IntArray(1)
    private var closed = false

    override val configuredWidth: Int get() = width
    override val configuredHeight: Int get() = height
    val configuredCapacity: Int get() = capacity

    init {
        val configErrors = StudioGpuMedia3OutputPoolPolicy.validate(width, height, capacity)
        require(configErrors.isEmpty()) { configErrors.joinToString() }
        checkGles3Context()
        val maxTextureSize = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxTextureSize, 0)
        require(width <= maxTextureSize[0] && height <= maxTextureSize[0]) {
            "Output dimensions exceed this device's GLES texture limit of ${maxTextureSize[0]} pixels per side."
        }
        allocateSlots()
    }

    /** Copies and publishes a frame. False means bounded output back-pressure (no slot free). */
    override fun publish(sourceTextureId: Int, sourceWidth: Int, sourceHeight: Int, presentationTimeUs: Long): Boolean {
        checkThread()
        check(!closed) { "Output texture pool is closed." }
        require(sourceTextureId > 0) { "Source texture ID must be valid." }
        require(sourceWidth == width && sourceHeight == height) {
            "Source texture dimensions must match the configured output pool."
        }
        require(presentationTimeUs >= 0L) { "Presentation timestamp cannot be negative." }
        check(allSlots.none { it.texture.texId == sourceTextureId }) {
            "Renderer source texture cannot alias a Media3 output-pool texture."
        }

        val slot = synchronized(this) { freeSlots.pollFirst() } ?: return false
        try {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, sourceFramebuffer[0])
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D, sourceTextureId, 0
            )
            val sourceStatus = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
            check(sourceStatus == GLES20.GL_FRAMEBUFFER_COMPLETE) {
                "Studio source texture framebuffer is incomplete: 0x${sourceStatus.toString(16)}"
            }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, slot.texture.texId)
            GLES20.glCopyTexSubImage2D(
                GLES20.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height
            )
            checkGl("copying rendered frame to Media3 output slot")

            val sync = GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE, 0)
            check(sync != 0L) { "Unable to fence Studio output texture; refusing to publish an unsynchronized frame." }
            try {
                GLES20.glFlush()
                checkGl("submitting Studio output fence")
            } catch (failure: Throwable) {
                GLES30.glDeleteSync(sync)
                throw failure
            }
            synchronized(this) {
                inUseByTimestamp.getOrPut(presentationTimeUs) { ArrayDeque() }.addLast(slot)
            }
            try {
                listener.onTextureRendered(this, slot.texture, presentationTimeUs, sync)
            } catch (failure: Throwable) {
                GLES30.glDeleteSync(sync)
                synchronized(this) { reclaim(presentationTimeUs, slot) }
                throw failure
            }
            return true
        } catch (failure: Throwable) {
            synchronized(this) {
                val stillInUse = inUseByTimestamp[presentationTimeUs]?.contains(slot) == true
                if (!stillInUse && !freeSlots.contains(slot)) freeSlots.addFirst(slot)
            }
            throw failure
        } finally {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        }
    }

    /** Media3 calls this when it has finished consuming the output texture. Any thread is allowed. */
    override fun releaseOutputTexture(presentationTimeUs: Long) {
        val released = synchronized(this) {
            val queue = inUseByTimestamp[presentationTimeUs] ?: return
            val slot = queue.pollFirst() ?: return
            if (queue.isEmpty()) inUseByTimestamp.remove(presentationTimeUs)
            freeSlots.addLast(slot)
            true
        }
        // The compositor session can now retry a batch held under output back-pressure.
        // The callback is deliberately outside the pool lock; the owner decides whether to
        // execute directly or marshal onto its serialized GL executor.
        if (released) onOutputSlotReleased?.invoke()
    }

    /** Propagate flush and reclaim slots after downstream has flushed its queued outputs. */
    fun flush() {
        checkThread()
        check(!closed) { "Output texture pool is closed." }
        listener.flush()
    }

    override fun close() {
        if (closed) return
        checkThread()
        check(inUseSlotCount() == 0) {
            "Cannot close Studio output pool while Media3 still holds output texture leases."
        }
        GLES20.glFinish()
        checkGl("finishing Studio output pool")
        GLES20.glDeleteFramebuffers(1, sourceFramebuffer, 0)
        allSlots.forEach { slot ->
            GLES20.glDeleteFramebuffers(1, intArrayOf(slot.texture.fboId), 0)
            GLES20.glDeleteTextures(1, intArrayOf(slot.texture.texId), 0)
        }
        synchronized(this) {
            allSlots.clear()
            freeSlots.clear()
            inUseByTimestamp.clear()
        }
        closed = true
    }

    @Synchronized
    override fun availableSlotCount(): Int = freeSlots.size

    @Synchronized
    fun inUseSlotCount(): Int = inUseByTimestamp.values.sumOf { it.size }

    private fun allocateSlots() {
        GLES20.glGenFramebuffers(1, sourceFramebuffer, 0)
        check(sourceFramebuffer[0] != 0) { "Unable to allocate Studio source-copy framebuffer." }
        try {
            repeat(capacity) {
                val textureIds = IntArray(1)
                val framebufferIds = IntArray(1)
                GLES20.glGenTextures(1, textureIds, 0)
                GLES20.glGenFramebuffers(1, framebufferIds, 0)
                if (textureIds[0] == 0 || framebufferIds[0] == 0) {
                    GLES20.glDeleteFramebuffers(1, framebufferIds, 0)
                    GLES20.glDeleteTextures(1, textureIds, 0)
                    error("Unable to allocate Studio Media3 output texture.")
                }
                val slot = Slot(GlTextureInfo(textureIds[0], framebufferIds[0], -1, width, height))
                allSlots += slot
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureIds[0])
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexImage2D(
                    GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
                    GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
                )
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebufferIds[0])
                GLES20.glFramebufferTexture2D(
                    GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                    GLES20.GL_TEXTURE_2D, textureIds[0], 0
                )
                val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
                check(status == GLES20.GL_FRAMEBUFFER_COMPLETE) {
                    "Studio output framebuffer is incomplete: 0x${status.toString(16)}"
                }
                freeSlots.addLast(slot)
            }
            checkGl("allocating Studio output pool")
        } catch (failure: Throwable) {
            allSlots.forEach { slot ->
                GLES20.glDeleteFramebuffers(1, intArrayOf(slot.texture.fboId), 0)
                GLES20.glDeleteTextures(1, intArrayOf(slot.texture.texId), 0)
            }
            allSlots.clear()
            freeSlots.clear()
            GLES20.glDeleteFramebuffers(1, sourceFramebuffer, 0)
            sourceFramebuffer[0] = 0
            throw failure
        } finally {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        }
    }

    private fun reclaim(timestampUs: Long, slot: Slot) {
        val queue = inUseByTimestamp[timestampUs] ?: return
        queue.remove(slot)
        if (queue.isEmpty()) inUseByTimestamp.remove(timestampUs)
        freeSlots.addLast(slot)
    }

    private fun checkGles3Context() {
        val version = GLES20.glGetString(GLES20.GL_VERSION).orEmpty()
        check(version.contains("OpenGL ES 3")) {
            "Studio Media3 output pool requires an OpenGL ES 3.0 context; found '$version'."
        }
    }

    private fun checkThread() {
        check(ownerThreadId == Thread.currentThread().id) {
            "Studio Media3 output pool must be used on its initializing GL thread."
        }
    }

    private fun checkGl(operation: String) {
        val errors = mutableListOf<Int>()
        var remaining = 16
        while (remaining-- > 0) {
            val error = GLES20.glGetError()
            if (error == GLES20.GL_NO_ERROR) break
            errors += error
        }
        check(errors.isEmpty()) {
            "GLES error while $operation: ${errors.joinToString { "0x${it.toString(16)}" }}"
        }
    }

}
