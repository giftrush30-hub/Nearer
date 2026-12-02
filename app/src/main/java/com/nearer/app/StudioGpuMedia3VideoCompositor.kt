package com.nearer.app

import android.content.Context
import android.opengl.GLES30
import android.opengl.EGLDisplay
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.GlObjectsProvider
import androidx.media3.common.GlTextureInfo
import androidx.media3.common.OverlaySettings
import androidx.media3.common.VideoCompositorSettings
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.DefaultVideoCompositor
import androidx.media3.effect.GlTextureProducer
import androidx.media3.effect.VideoCompositor
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.TimeUnit

/**
 * NeaRer's GLES3 multi-input compositor. All texture work is serialized on the graph executor;
 * Media3 producer fences are handed into the lease/session path rather than discarded.
 *
 * Devices without GLES3 and compositions with more than eight visual inputs use Media3's
 * source-over compositor as a safe compatibility fallback.
 */
@UnstableApi
internal class StudioGpuMedia3VideoCompositor(
    private val context: Context,
    private val glObjectsProvider: GlObjectsProvider,
    private val glExecutor: ExecutorService,
    private val listener: VideoCompositor.Listener,
    private val textureOutputListener: GlTextureProducer.Listener,
    private val outputCapacity: Int
) : VideoCompositor {
    private val registeredInputs = linkedSetOf<Int>()
    private val endedInputs = mutableSetOf<Int>()
    private val inputSizes = linkedMapOf<Int, Size>()
    private var settings: VideoCompositorSettings = VideoCompositorSettings.DEFAULT
    private var glThreadId: Long? = null
    private var bundle: RuntimeBundle? = null
    private var fallback: DefaultVideoCompositor? = null
    private var released = false
    private var endedNotified = false
    private var flushing = false

    private data class RuntimeBundle(
        val display: EGLDisplay,
        val placeholderSurface: android.opengl.EGLSurface,
        val leases: StudioGpuMedia3LeaseRegistry,
        val fences: StudioGpuMedia3FenceLifecycle,
        val renderer: StudioGpuBlendPassRenderer,
        val outputPool: StudioGpuMedia3OutputTexturePool,
        val session: StudioGpuMedia3CompositorSession
    )

    override fun registerInputSource(inputIndex: Int) = onGl {
        check(!released)
        require(inputIndex >= 0)
        check(registeredInputs.add(inputIndex)) { "Input $inputIndex is already registered." }
        if (fallback != null) {
            fallback!!.registerInputSource(inputIndex)
        } else if (registeredInputs.size > StudioGpuBlendPlanner.MAX_SIMULTANEOUS_LAYERS) {
            ensureFallback()
        }
    }

    /** Called by StudioMultipleInputVideoGraph after each input stream format is registered. */
    fun setInputFormat(inputIndex: Int, format: Format) = onGl {
        if (format.width > 0 && format.height > 0) {
            inputSizes[inputIndex] = Size(format.width, format.height)
        }
    }

    override fun setVideoCompositorSettings(videoCompositorSettings: VideoCompositorSettings) = onGl {
        settings = videoCompositorSettings
        fallback?.setVideoCompositorSettings(videoCompositorSettings)
        Unit
    }

    override fun signalEndOfInputSource(inputIndex: Int) = onGl {
        check(inputIndex in registeredInputs) { "Unknown compositor input $inputIndex." }
        if (!endedInputs.add(inputIndex)) return@onGl
        val activeFallback = fallback
        if (activeFallback != null) {
            activeFallback.signalEndOfInputSource(inputIndex)
            return@onGl
        }
        bundle?.session?.signalEndOfInput(inputIndex)
        maybeNotifyEnded()
    }

    override fun queueInputTexture(
        inputIndex: Int,
        textureProducer: GlTextureProducer,
        inputTexture: GlTextureInfo,
        colorInfo: ColorInfo,
        presentationTimeUs: Long
    ) = queueInputTextureWithSync(
        inputIndex, textureProducer, inputTexture, colorInfo, presentationTimeUs, null
    )

    /** Private graph hand-off that preserves the sync object from DefaultVideoFrameProcessor. */
    fun queueInputTextureWithSync(
        inputIndex: Int,
        textureProducer: GlTextureProducer,
        inputTexture: GlTextureInfo,
        colorInfo: ColorInfo,
        presentationTimeUs: Long,
        producerSyncObject: Long?
    ) = onGl {
        check(!released)
        if (flushing) {
            producerSyncObject?.takeIf { it > 0L }?.let(GLES30::glDeleteSync)
            textureProducer.releaseOutputTexture(presentationTimeUs)
            return@onGl
        }
        if (producerSyncObject != null && producerSyncObject <= 0L) {
            textureProducer.releaseOutputTexture(presentationTimeUs)
            listener.onError(
                VideoFrameProcessingException.from(
                    IllegalStateException("Media3 supplied an invalid producer GL fence.")
                )
            )
            return@onGl
        }
        if (fallback != null) {
            try {
                fallback!!.queueInputTexture(inputIndex, textureProducer, inputTexture, colorInfo, presentationTimeUs)
            } finally {
                producerSyncObject?.takeIf { it > 0L }?.let(GLES30::glDeleteSync)
            }
            return@onGl
        }
        check(inputIndex in registeredInputs) { "Unknown compositor input $inputIndex." }
        val runtime = try {
            ensureRuntime()
        } catch (initializationFailure: Throwable) {
            try {
                ensureFallback()
            } catch (fallbackFailure: Throwable) {
                initializationFailure.addSuppressed(fallbackFailure)
                producerSyncObject?.takeIf { it > 0L }?.let(GLES30::glDeleteSync)
                textureProducer.releaseOutputTexture(presentationTimeUs)
                throw initializationFailure
            }
            try {
                fallback!!.queueInputTexture(inputIndex, textureProducer, inputTexture, colorInfo, presentationTimeUs)
            } finally {
                producerSyncObject?.takeIf { it > 0L }?.let(GLES30::glDeleteSync)
            }
            return@onGl
        }
        val result = runtime.session.offerInputTexture(
            inputId = inputIndex,
            producer = textureProducer,
            textureInfo = inputTexture,
            colorInfo = colorInfo,
            presentationTimeUs = presentationTimeUs,
            producerSyncObject = producerSyncObject
        )
        if (result != StudioGpuMedia3OfferResult.ACCEPTED) {
            throw IllegalStateException("NeaRer GPU compositor rejected input $inputIndex: $result")
        }
        maybeNotifyEnded()
    }

    override fun releaseOutputTexture(presentationTimeUs: Long) = onGl {
        fallback?.releaseOutputTexture(presentationTimeUs)
        val runtime = bundle
        if (runtime != null) {
            runtime.outputPool.releaseOutputTexture(presentationTimeUs)
            if (!flushing) {
                runtime.session.drain()
                maybeNotifyEnded()
            }
        }
    }

    /** Stop accepting frames before upstream processors begin a seek/flush. */
    fun beginFlush() = onGl {
        flushing = true
    }

    /** Flush the output producer after the graph has flushed all input processors. */
    fun flushOutput() = onGl {
        bundle?.let { runtime ->
            runtime.session.flush()
            check(runtime.outputPool.inUseSlotCount() == 0) {
                "Composition processor still owns output textures after graph flush."
            }
            runtime.outputPool.flush()
        }
        endedInputs.clear()
        endedNotified = false
        flushing = false
    }

    override fun release() {
        onGl {
            if (released) return@onGl
            released = true
            fallback?.release()
            fallback = null
            bundle?.let { runtime ->
                runtime.session.close()
                check(runtime.outputPool.inUseSlotCount() == 0) {
                    "Composition processor still owns NeaRer output textures during compositor release."
                }
                runtime.outputPool.close()
                runtime.renderer.close()
                GlUtil.destroyEglSurface(runtime.display, runtime.placeholderSurface)
            }
            bundle = null
        }
    }

    private fun ensureFallback() {
        if (fallback != null) return
        check(bundle == null) { "Cannot change compositor backend after rendering has started." }
        fallback = DefaultVideoCompositor(
            context,
            glObjectsProvider,
            glExecutor,
            listener,
            textureOutputListener,
            outputCapacity
        ).also { it.setVideoCompositorSettings(settings) }
        registeredInputs.forEach(fallback!!::registerInputSource)
        endedInputs.forEach(fallback!!::signalEndOfInputSource)
    }

    private fun ensureRuntime(): RuntimeBundle {
        bundle?.let { return it }
        check(fallback == null) { "Fallback compositor is active." }
        check(registeredInputs.isNotEmpty()) { "No compositor inputs have been registered." }
        check(inputSizes.keys.containsAll(registeredInputs)) {
            "Every video input format must be registered before the first composition frame."
        }
        check(registeredInputs.size <= StudioGpuBlendPlanner.MAX_SIMULTANEOUS_LAYERS) {
            "GPU compositor supports at most eight visual inputs."
        }

        val sizes = registeredInputs.map { inputSizes.getValue(it) }
        val requested = settings.getOutputSize(sizes.toMutableList())
        val outputWidth = if (requested.width > 0) requested.width else sizes.maxOf { it.width }
        val outputHeight = if (requested.height > 0) requested.height else sizes.maxOf { it.height }
        require(outputWidth > 0 && outputHeight > 0) { "Compositor output dimensions are invalid." }

        val display = GlUtil.getDefaultEglDisplay()
        val context = glObjectsProvider.createEglContext(
            display, 3, GlUtil.EGL_CONFIG_ATTRIBUTES_RGBA_8888
        )
        val placeholder = glObjectsProvider.createFocusedPlaceholderEglSurface(context, display)

        val leases = StudioGpuMedia3LeaseRegistry()
        var fences: StudioGpuMedia3FenceLifecycle? = null
        var renderer: StudioGpuBlendPassRenderer? = null
        var outputPool: StudioGpuMedia3OutputTexturePool? = null
        try {
            fences = StudioGpuMedia3FenceLifecycle(leases)
            renderer = StudioGpuBlendPassRenderer().also { it.initialize(outputWidth, outputHeight) }
            outputPool = StudioGpuMedia3OutputTexturePool(
                outputWidth, outputHeight, outputCapacity, textureOutputListener
            )
            val batchProcessor = StudioGpuMedia3BlendBatchProcessor(
                leases, checkNotNull(fences), checkNotNull(renderer)
            )
            val publisher = StudioGpuMedia3FrameOutputPipeline(
                batchProcessor, checkNotNull(outputPool), outputWidth, outputHeight
            )
            val ids = registeredInputs.sorted()
            val session = StudioGpuMedia3CompositorSession(
                inputIds = ids,
                leases = leases,
                fences = checkNotNull(fences),
                publisher = publisher,
                layerConfigsAt = { timeUs ->
                    ids.map { id ->
                        val overlay: OverlaySettings = settings.getOverlaySettings(id, timeUs)
                        val zIndex = (settings as? StudioMedia3VideoCompositorSettings)
                            ?.zIndexFor(id) ?: StudioGpuMedia3ZOrder.defaultSourceOverZIndex(id)
                        StudioGpuMedia3BlendLayerConfig.fromOverlaySettings(id, zIndex, overlay)
                    }
                },
                maxQueuedFramesPerInput = 3
            )
            val runtime = RuntimeBundle(
                display, placeholder, leases, checkNotNull(fences), checkNotNull(renderer),
                checkNotNull(outputPool), session
            ).also { bundle = it }
            // A stream may have ended before the first texture caused lazy GL initialization.
            // Carry that EOS state into the newly-created synchronizer instead of waiting forever.
            endedInputs.sorted().forEach { inputId -> runtime.session.signalEndOfInput(inputId) }
            runtime
        } catch (failure: Throwable) {
            runCatching { fences?.finishAndReleaseAll() }
            runCatching { outputPool?.close() }
            runCatching { renderer?.close() }
            runCatching { GlUtil.destroyEglSurface(display, placeholder) }
            throw failure
        }
    }

    private fun maybeNotifyEnded() {
        if (flushing || fallback != null || endedNotified || endedInputs.size != registeredInputs.size) return
        val runtime = bundle
        if (runtime == null) {
            endedNotified = true
            listener.onEnded()
            return
        }
        runtime.session.drain()
        if (runtime.leases.size() == 0 && runtime.outputPool.inUseSlotCount() == 0) {
            endedNotified = true
            listener.onEnded()
        }
    }

    private fun <T> onGl(block: () -> T): T {
        if (glThreadId == Thread.currentThread().id) return block()
        val future = glExecutor.submit(Callable {
            if (glThreadId == null) glThreadId = Thread.currentThread().id
            check(glThreadId == Thread.currentThread().id) {
                "NeaRer compositor executor changed threads."
            }
            block()
        })
        return try {
            future.get(10, TimeUnit.SECONDS)
        } catch (failure: java.util.concurrent.ExecutionException) {
            val cause = failure.cause ?: failure
            listener.onError(VideoFrameProcessingException.from(cause as? Exception ?: RuntimeException(cause)))
            throw cause
        } catch (failure: Throwable) {
            listener.onError(VideoFrameProcessingException.from(failure as? Exception ?: RuntimeException(failure)))
            throw failure
        }
    }
}
