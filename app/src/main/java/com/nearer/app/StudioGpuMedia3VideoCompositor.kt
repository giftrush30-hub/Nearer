package com.nearer.app

import android.opengl.GLES20
import androidx.media3.common.ColorInfo
import androidx.media3.common.GlTextureInfo
import androidx.media3.common.VideoCompositorSettings
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlTextureProducer
import androidx.media3.effect.VideoCompositor
import java.util.concurrent.ExecutorService

/**
 * Live Media3 VideoCompositor backed by Studio's bounded GPU frame-selection pipeline.
 *
 * Media3 may call this interface from arbitrary threads. All queue ownership, GLES work,
 * frame-selection state and resource teardown are serialized on the graph executor. Input
 * textures are never read on the caller thread and are returned only after the selection
 * session's GPU completion fence has signaled.
 *
 * The first registered input is the output clock. The compositor waits for that input's first
 * texture before allocating output targets, so output dimensions come from the primary stream.
 * Early secondary frames are retained in small bounded queues until initialization completes.
 */
@UnstableApi
internal class StudioGpuMedia3VideoCompositor(
    private val glExecutor: ExecutorService,
    private val listener: VideoCompositor.Listener,
    private val outputListener: GlTextureProducer.Listener,
    private val outputCapacity: Int = 1,
    private val maxFrameTimestampSkewUs: Long = 50_000L
) : VideoCompositor {
    private data class PendingInput(
        val inputId: Int,
        val producer: GlTextureProducer,
        val texture: GlTextureInfo,
        val colorInfo: ColorInfo,
        val presentationTimeUs: Long
    )

    private val registeredInputIds = mutableListOf<Int>()
    private val pendingByInput = linkedMapOf<Int, ArrayDeque<PendingInput>>()
    private val endedInputs = mutableSetOf<Int>()

    @Volatile private var compositorSettings: VideoCompositorSettings = VideoCompositorSettings.DEFAULT
    @Volatile private var released = false
    @Volatile private var flushing = false
    @Volatile private var glThreadId: Long? = null

    // The following fields are only accessed on glExecutor's serialized GL thread.
    private var leases: StudioGpuMedia3LeaseRegistry? = null
    private var session: StudioGpuMedia3FrameSelectionSession? = null
    private var publisher: StudioGpuMedia3SelectionBlendPublisher? = null
    // Media3 may return output textures from a thread other than the graph GL executor.
    // Publish/clear the pool reference atomically with visibility for that callback.
    @Volatile private var outputPool: StudioGpuMedia3OutputTexturePool? = null
    private var endedCallbackSent = false

    init {
        require(outputCapacity in 1..StudioGpuMedia3OutputPoolPolicy.MAX_CAPACITY)
        require(maxFrameTimestampSkewUs >= 0L)
    }

    override fun registerInputSource(inputIndex: Int) {
        require(inputIndex >= 0)
        synchronized(registeredInputIds) {
            check(!released) { "Studio Media3 compositor is released." }
            check(session == null) { "All Media3 inputs must be registered before the first primary frame." }
            require(inputIndex !in registeredInputIds) { "Media3 input $inputIndex is already registered." }
            require(registeredInputIds.size < StudioGpuBlendPlanner.MAX_SIMULTANEOUS_LAYERS) {
                "Studio supports at most ${StudioGpuBlendPlanner.MAX_SIMULTANEOUS_LAYERS} simultaneous GPU layers."
            }
            registeredInputIds += inputIndex
            pendingByInput[inputIndex] = ArrayDeque()
        }
    }

    override fun queueInputTexture(
        inputIndex: Int,
        textureProducer: GlTextureProducer,
        inputTexture: GlTextureInfo,
        colorInfo: ColorInfo,
        presentationTimeUs: Long
    ) {
        if (released) {
            textureProducer.releaseOutputTexture(presentationTimeUs)
            return
        }
        try {
            glExecutor.execute {
                glThreadId = Thread.currentThread().id
                if (released || flushing) {
                    textureProducer.releaseOutputTexture(presentationTimeUs)
                    return@execute
                }
                var ownershipTransferred = false
                try {
                    val ids = synchronized(registeredInputIds) { registeredInputIds.toList() }
                    check(inputIndex in ids) { "Unregistered Studio compositor input $inputIndex." }
                    check(inputIndex !in endedInputs) { "Studio compositor input $inputIndex already ended." }
                    check(session != null || ids.first() !in endedInputs) {
                        "The primary Studio compositor input ended before producing a frame."
                    }
                    val pending = PendingInput(inputIndex, textureProducer, inputTexture, colorInfo, presentationTimeUs)
                    if (session == null) {
                        val queue = checkNotNull(pendingByInput[inputIndex])
                        check(queue.size < MAX_PENDING_FRAMES_PER_INPUT) {
                            "Studio compositor initialization queue is full for input $inputIndex."
                        }
                        queue.addLast(pending)
                        ownershipTransferred = true
                        if (inputIndex == ids.first()) initializeFromPrimary(inputTexture)
                    } else {
                        // Once offered, the session owns release responsibility even if a
                        // downstream render fails while draining this newly accepted frame.
                        ownershipTransferred = true
                        offer(pending)
                    }
                } catch (failure: Throwable) {
                    if (!ownershipTransferred) {
                        runCatching { textureProducer.releaseOutputTexture(presentationTimeUs) }
                            .exceptionOrNull()?.let(failure::addSuppressed)
                    }
                    reportError(failure, presentationTimeUs)
                }
            }
        } catch (failure: Throwable) {
            textureProducer.releaseOutputTexture(presentationTimeUs)
            reportError(failure, presentationTimeUs)
        }
    }

    override fun setVideoCompositorSettings(settings: VideoCompositorSettings) {
        compositorSettings = settings
    }

    override fun signalEndOfInputSource(inputIndex: Int) {
        if (released || flushing) return
        glExecutor.execute {
            if (released || flushing || inputIndex !in registeredInputIds) return@execute
            if (!endedInputs.add(inputIndex)) return@execute
            if (session == null) {
                if (inputIndex == registeredInputIds.firstOrNull()) {
                    // The primary stream defines output cadence. Without its first frame no
                    // composition can ever be produced, so release every buffered secondary.
                    pendingByInput.values.forEach { queue ->
                        queue.forEach { it.producer.releaseOutputTexture(it.presentationTimeUs) }
                        queue.clear()
                    }
                } else {
                    pendingByInput[inputIndex]?.forEach { it.producer.releaseOutputTexture(it.presentationTimeUs) }
                    pendingByInput[inputIndex]?.clear()
                }
            } else {
                try {
                    session?.signalEndOfInput(inputIndex)
                    if (endedInputs.containsAll(registeredInputIds)) {
                        // EOS is the one point where a blocking GPU finish is appropriate:
                        // no more frames will be submitted, and it makes producer-lease
                        // reclamation deterministic before the compositor announces onEnded.
                        GLES20.glFinish()
                        session?.drain()
                    }
                    maybeNotifyEnded()
                } catch (failure: Throwable) {
                    reportError(failure)
                }
            }
            maybeNotifyEnded()
        }
    }

    /** Stop accepting and publishing frames before the graph flushes its downstream processor. */
    fun beginFlush() {
        if (!released) flushing = true
    }

    /** Reset queued frames and GPU leases after a Media3 seek/flush, keeping inputs registered. */
    fun flush() {
        if (released) return
        flushing = true
        runOnGlThreadAndWait {
            var failure: Throwable? = null
            try {
                session?.close()
            } catch (caught: Throwable) {
                failure = caught
            }
            session = null
            try {
                publisher?.close()
            } catch (caught: Throwable) {
                if (failure == null) failure = caught else failure.addSuppressed(caught)
            }
            publisher = null
            outputPool = null
            leases = null
            pendingByInput.values.forEach { queue ->
                queue.forEach { pending ->
                    runCatching { pending.producer.releaseOutputTexture(pending.presentationTimeUs) }
                        .exceptionOrNull()?.let { caught ->
                            if (failure == null) failure = caught else failure.addSuppressed(caught)
                        }
                }
                queue.clear()
            }
            endedInputs.clear()
            endedCallbackSent = false
            failure?.let { throw it }
            flushing = false
        }
    }

    override fun releaseOutputTexture(presentationTimeUs: Long) {
        outputPool?.releaseOutputTexture(presentationTimeUs)
    }

    override fun release() {
        if (released) return
        released = true
        // The graph releases its composition processor before the compositor and then queues
        // GlObjectsProvider teardown on this same executor. This task therefore runs after
        // downstream has returned any output slots.
        glExecutor.execute {
            var failure: Throwable? = null
            try {
                session?.close()
            } catch (caught: Throwable) {
                failure = caught
            }
            try {
                publisher?.close()
            } catch (caught: Throwable) {
                if (failure == null) failure = caught else failure.addSuppressed(caught)
            }
            pendingByInput.values.forEach { queue ->
                queue.forEach { pending ->
                    runCatching { pending.producer.releaseOutputTexture(pending.presentationTimeUs) }
                        .exceptionOrNull()?.let { caught ->
                            if (failure == null) failure = caught else failure.addSuppressed(caught)
                        }
                }
                queue.clear()
            }
            session = null
            publisher = null
            outputPool = null
            leases = null
            failure?.let { reportError(it) }
        }
    }

    private fun initializeFromPrimary(primaryTexture: GlTextureInfo) {
        check(session == null)
        val ids = synchronized(registeredInputIds) { registeredInputIds.toList() }
        require(ids.isNotEmpty() && ids.first() in pendingByInput)
        val primarySize = Size(primaryTexture.width, primaryTexture.height)
        val requestedSize = compositorSettings.getOutputSize(mutableListOf(primarySize))
        val width = requestedSize.width.takeIf { it > 0 } ?: primaryTexture.width
        val height = requestedSize.height.takeIf { it > 0 } ?: primaryTexture.height

        require(StudioGpuBlendPassRenderer.validateDimensions(width, height).isEmpty()) {
            StudioGpuBlendPassRenderer.validateDimensions(width, height).joinToString()
        }
        require(StudioGpuMedia3OutputPoolPolicy.validate(width, height, outputCapacity).isEmpty()) {
            StudioGpuMedia3OutputPoolPolicy.validate(width, height, outputCapacity).joinToString()
        }
        val registry = StudioGpuMedia3LeaseRegistry()
        val renderer = StudioGpuBlendPassRenderer()
        var frameSession: StudioGpuMedia3FrameSelectionSession? = null
        val pool = StudioGpuMedia3OutputTexturePool(
            width = width,
            height = height,
            capacity = outputCapacity,
            listener = outputListener,
            onOutputSlotReleased = {
                if (!released && !flushing) glExecutor.execute {
                    glThreadId = Thread.currentThread().id
                    try {
                        session?.drain()
                        maybeNotifyEnded()
                    } catch (failure: Throwable) {
                        reportError(failure)
                    }
                }
            }
        )
        val blendPublisher = StudioGpuMedia3SelectionBlendPublisher(
            outputWidth = width,
            outputHeight = height,
            renderer = renderer,
            outputPool = pool,
            maxFrameTimestampSkewUs = maxFrameTimestampSkewUs
        )
        try {
            blendPublisher.initialize()
            frameSession = StudioGpuMedia3FrameSelectionSession(
                inputIds = ids,
                leases = registry,
                fences = StudioGpuMedia3SelectionGlFenceTracker(),
                publisher = blendPublisher,
                layerConfigsAt = { timeUs ->
                    val settings = compositorSettings
                    ids.map { id ->
                        val overlay = settings.getOverlaySettings(id, timeUs)
                        val zIndex = (settings as? StudioMedia3VideoCompositorSettings)
                            ?.zIndexFor(id)
                            ?: StudioGpuMedia3ZOrder.defaultSourceOverZIndex(id)
                        StudioGpuMedia3BlendLayerConfig.fromOverlaySettings(
                            inputId = id,
                            zIndex = zIndex,
                            overlaySettings = overlay,
                            blendModeCode = (settings as? StudioGpuMedia3BlendModeSettings)
                                ?.blendModeCodeForInput(id)
                                ?: StudioGpuBlendModeCode.NORMAL
                        )
                    }
                },
                maxQueuedFramesPerInput = 8
            )
            leases = registry
            outputPool = pool
            publisher = blendPublisher
            session = checkNotNull(frameSession)
            ids.forEach { id ->
                val queue = checkNotNull(pendingByInput[id])
                while (queue.isNotEmpty()) offer(queue.removeFirst())
            }
            endedInputs.forEach { id -> frameSession?.signalEndOfInput(id) }
        } catch (failure: Throwable) {
            runCatching { session?.close() }.exceptionOrNull()?.let(failure::addSuppressed)
            session = null
            runCatching { blendPublisher.close() }.exceptionOrNull()?.let(failure::addSuppressed)
            outputPool = null
            publisher = null
            leases = null
            pendingByInput.values.forEach { queue ->
                queue.forEach { pending ->
                    runCatching { pending.producer.releaseOutputTexture(pending.presentationTimeUs) }
                        .exceptionOrNull()?.let(failure::addSuppressed)
                }
                queue.clear()
            }
            throw failure
        }
    }

    private fun offer(frame: PendingInput) {
        val currentSession = checkNotNull(session)
        when (currentSession.offerInputTexture(
            inputId = frame.inputId,
            producer = frame.producer,
            textureInfo = frame.texture,
            colorInfo = frame.colorInfo,
            presentationTimeUs = frame.presentationTimeUs
        )) {
            StudioGpuMedia3SelectionOfferResult.ACCEPTED -> Unit
            StudioGpuMedia3SelectionOfferResult.UNKNOWN_INPUT,
            StudioGpuMedia3SelectionOfferResult.INPUT_ENDED,
            StudioGpuMedia3SelectionOfferResult.NON_MONOTONIC_TIMESTAMP,
            StudioGpuMedia3SelectionOfferResult.BACK_PRESSURE,
            StudioGpuMedia3SelectionOfferResult.DUPLICATE_TEXTURE_TOKEN,
            StudioGpuMedia3SelectionOfferResult.INVALID_PRODUCER_FENCE ->
                reportError(IllegalStateException("Studio compositor rejected input ${frame.inputId} at ${frame.presentationTimeUs} us."), frame.presentationTimeUs)
        }
    }

    private fun runOnGlThreadAndWait(block: () -> Unit) {
        if (glThreadId == Thread.currentThread().id) {
            block()
            return
        }
        try {
            glExecutor.submit { block() }.get()
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IllegalStateException("Interrupted while flushing Studio's GPU compositor.", interrupted)
        } catch (failure: java.util.concurrent.ExecutionException) {
            throw IllegalStateException("Studio GPU compositor flush failed.", failure.cause ?: failure)
        }
    }

    private fun maybeNotifyEnded() {
        if (endedCallbackSent || !endedInputs.containsAll(registeredInputIds)) return
        if (pendingByInput.values.any { it.isNotEmpty() }) return
        if ((leases?.size() ?: 0) != 0) return
        if ((outputPool?.inUseSlotCount() ?: 0) != 0) return
        endedCallbackSent = true
        listener.onEnded()
    }

    private fun reportError(failure: Throwable, presentationTimeUs: Long = androidx.media3.common.C.TIME_UNSET) {
        val exception = if (presentationTimeUs == androidx.media3.common.C.TIME_UNSET) {
            VideoFrameProcessingException(failure)
        } else {
            VideoFrameProcessingException(failure, presentationTimeUs)
        }
        listener.onError(exception)
    }

    private companion object {
        const val MAX_PENDING_FRAMES_PER_INPUT = 2
    }
}
