package com.nearer.app

import android.content.Context
import android.opengl.GLES30
import android.opengl.EGLDisplay
import androidx.media3.common.ColorInfo
import androidx.media3.common.GlObjectsProvider
import androidx.media3.common.GlTextureInfo
import androidx.media3.common.OverlaySettings
import androidx.media3.common.VideoCompositorSettings
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlUtil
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
        val publisher: StudioGpuMedia3AdaptiveBatchPublisher,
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
        if (inputIndex !in registeredInputs || inputIndex in endedInputs) {
            producerSyncObject?.takeIf { it > 0L }?.let(GLES30::glDeleteSync)
            textureProducer.releaseOutputTexture(presentationTimeUs)
            listener.onError(
                VideoFrameProcessingException.from(
                    IllegalStateException("Frame arrived for an unknown or ended compositor input $inputIndex.")
                )
            )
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
        val result = try {
            runtime.session.offerInputTexture(
                inputId = inputIndex,
                producer = textureProducer,
                textureInfo = inputTexture,
                colorInfo = colorInfo,
                presentationTimeUs = presentationTimeUs,
                producerSyncObject = producerSyncObject
            )
        } catch (unsupportedSize: StudioGpuMedia3UnsupportedOutputSizeException) {
            switchToFallback(runtime, unsupportedSize)
            return@onGl
        }
        if (result != StudioGpuMedia3OfferResult.ACCEPTED) {
            throw IllegalStateException("NeaRer GPU compositor rejected input $inputIndex: $result")
        }
        maybeNotifyEnded()
    }

    override fun releaseOutputTexture(presentationTimeUs: Long) = onGl {
        fallback?.releaseOutputTexture(presentationTimeUs)
        val runtime = bundle
        if (runtime != null) {
            runtime.publisher.releaseOutputTexture(presentationTimeUs)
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
            check(runtime.publisher.inUseSlotCount() == 0) {
                "Composition processor still owns output textures after graph flush."
            }
            runtime.publisher.flush()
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
                check(runtime.publisher.inUseSlotCount() == 0) {
                    "Composition processor still owns NeaRer output textures during compositor release."
                }
                runtime.publisher.close()
                GlUtil.destroyEglSurface(runtime.display, runtime.placeholderSurface)
            }
            bundle = null
        }
    }

    /**
     * The GPU path has a deliberate 128 MiB allocation budget. If a real batch exceeds it,
     * release the custom session and continue with Media3's stock compositor instead of
     * silently reducing output resolution or crashing the editor.
     */
    private fun switchToFallback(
        runtime: RuntimeBundle,
        unsupportedSize: StudioGpuMedia3UnsupportedOutputSizeException
    ) {
        try {
            runtime.session.close()
            check(runtime.publisher.inUseSlotCount() == 0) {
                "Cannot switch compositor backend while Media3 still owns output textures."
            }
            runtime.publisher.close()
            GlUtil.destroyEglSurface(runtime.display, runtime.placeholderSurface)
            bundle = null
            ensureFallback()
        } catch (cleanupFailure: Throwable) {
            unsupportedSize.addSuppressed(cleanupFailure)
            listener.onError(VideoFrameProcessingException.from(unsupportedSize))
            throw unsupportedSize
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
        check(registeredInputs.size <= StudioGpuBlendPlanner.MAX_SIMULTANEOUS_LAYERS) {
            "GPU compositor supports at most eight visual inputs."
        }

        val display = GlUtil.getDefaultEglDisplay()
        val eglContext = glObjectsProvider.createEglContext(
            display, 3, GlUtil.EGL_CONFIG_ATTRIBUTES_RGBA_8888
        )
        val placeholder = glObjectsProvider.createFocusedPlaceholderEglSurface(eglContext, display)

        val leases = StudioGpuMedia3LeaseRegistry()
        var fences: StudioGpuMedia3FenceLifecycle? = null
        var publisher: StudioGpuMedia3AdaptiveBatchPublisher? = null
        var session: StudioGpuMedia3CompositorSession? = null
        try {
            fences = StudioGpuMedia3FenceLifecycle(leases)
            publisher = StudioGpuMedia3AdaptiveBatchPublisher(
                leases = leases,
                fences = checkNotNull(fences),
                settingsAt = { settings },
                textureOutputListener = textureOutputListener,
                outputCapacity = outputCapacity
            )
            val ids = registeredInputs.sorted()
            session = StudioGpuMedia3CompositorSession(
                inputIds = ids,
                leases = leases,
                fences = checkNotNull(fences),
                publisher = checkNotNull(publisher),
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
            // A stream may have ended before the first texture caused lazy GL initialization.
            // Carry that EOS state into the newly-created synchronizer instead of waiting forever.
            endedInputs.sorted().forEach { inputId -> checkNotNull(session).signalEndOfInput(inputId) }
            return RuntimeBundle(
                display = display,
                placeholderSurface = placeholder,
                leases = leases,
                publisher = checkNotNull(publisher),
                session = checkNotNull(session)
            ).also { bundle = it }
        } catch (failure: Throwable) {
            runCatching {
                if (session != null) session.close() else fences?.finishAndReleaseAll()
            }.onFailure(failure::addSuppressed)
            runCatching { publisher?.close() }.onFailure(failure::addSuppressed)
            runCatching { GlUtil.destroyEglSurface(display, placeholder) }.onFailure(failure::addSuppressed)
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
        if (runtime.leases.size() == 0 && runtime.publisher.inUseSlotCount() == 0) {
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
