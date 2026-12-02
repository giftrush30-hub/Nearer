package com.nearer.app

import android.opengl.GLES30
import androidx.media3.common.ColorInfo
import androidx.media3.common.GlTextureInfo
import androidx.media3.effect.GlTextureProducer
import androidx.media3.common.util.UnstableApi
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Retains the Media3 producer/texture/color metadata for one queued compositor input.
 *
 * The input texture remains owned by [producer]. Call [releaseOnGlThread] only after the
 * GPU has finished sampling it, on the graph's GL executor. This releases the producer's
 * output slot; it must not delete the texture or call GlTextureInfo.release() directly.
 */
@UnstableApi
internal class StudioGpuMedia3InputLease(
    val inputId: Int,
    val producer: GlTextureProducer,
    val textureInfo: GlTextureInfo,
    val colorInfo: ColorInfo,
    val presentationTimeUs: Long,
    producerSyncObject: Long? = null,
    private val deleteProducerFence: (Long) -> Unit = { GLES30.glDeleteSync(it) }
) {
    private val released = AtomicBoolean(false)
    private val producerFenceHandle = AtomicLong(producerSyncObject ?: 0L)
    val producerSyncObject: Long? get() = producerFenceHandle.get().takeIf { it > 0L }

    init {
        require(inputId >= 0) { "Media3 input ID must be non-negative." }
        require(textureInfo.texId > 0) { "Media3 input texture ID must be valid." }
        require(textureInfo.width > 0 && textureInfo.height > 0) {
            "Media3 input texture dimensions must be positive."
        }
        require(presentationTimeUs >= 0L) { "Presentation timestamp cannot be negative." }
        require(producerSyncObject == null || producerSyncObject > 0L) {
            "Producer GL sync handle must be null or a positive handle."
        }
    }

    val textureId: Int get() = textureInfo.texId
    val width: Int get() = textureInfo.width
    val height: Int get() = textureInfo.height
    val isReleased: Boolean get() = released.get()

    /**
     * Transfers the producer fence to the GL wait operation. Once taken, this lease will not
     * delete it during release; the fence controller becomes responsible for deleting it.
     */
    fun takeProducerSyncObject(): Long? =
        producerFenceHandle.getAndSet(0L).takeIf { it > 0L }

    /** Returns true only for the call that actually released this producer slot. */
    fun releaseOnGlThread(): Boolean {
        if (!released.compareAndSet(false, true)) return false
        try {
            // Rejected, stale, unmatched and shutdown frames may never reach the renderer's
            // fence-wait path. Their callback sync object still belongs to this lease.
            val unconsumedFence = producerFenceHandle.get()
            if (unconsumedFence > 0L) {
                deleteProducerFence(unconsumedFence)
                producerFenceHandle.compareAndSet(unconsumedFence, 0L)
            }
            producer.releaseOutputTexture(presentationTimeUs)
            return true
        } catch (failure: Throwable) {
            // Preserve retryability if Media3 rejects the release operation.
            released.set(false)
            throw failure
        }
    }
}

/**
 * Thread-safe token registry joining the pure frame synchronizer to Media3 input leases.
 * All producer release calls still occur on the caller's GL executor, never on this map's
 * calling thread implicitly.
 */
@UnstableApi
internal class StudioGpuMedia3LeaseRegistry : StudioGpuMedia3SessionLeaseStore {
    private val leases = java.util.concurrent.ConcurrentHashMap<Long, StudioGpuMedia3InputLease>()

    @Synchronized
    override fun retain(token: Long, lease: StudioGpuMedia3InputLease): Boolean {
        require(token > 0L) { "Texture lease token must be positive." }
        return leases.putIfAbsent(token, lease) == null
    }

    @Synchronized
    override fun releaseOnGlThread(token: Long): Boolean {
        val lease = leases[token] ?: return false
        lease.releaseOnGlThread()
        leases.remove(token, lease)
        return true
    }

    /** Removes and releases every retained input; caller must invoke on the GL executor. */
    @Synchronized
    fun releaseAllOnGlThread(): Int {
        val pending = leases.entries.toList()
        var releasedCount = 0
        pending.forEach { entry ->
            if (leases[entry.key] === entry.value) {
                entry.value.releaseOnGlThread()
                leases.remove(entry.key, entry.value)
                releasedCount++
            }
        }
        return releasedCount
    }

    @Synchronized
    override fun get(token: Long): StudioGpuMedia3InputLease? = leases[token]

    @Synchronized
    override fun contains(token: Long): Boolean = leases.containsKey(token)

    override fun size(): Int = leases.size
}
