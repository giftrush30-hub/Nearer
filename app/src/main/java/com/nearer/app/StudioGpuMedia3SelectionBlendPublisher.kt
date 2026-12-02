package com.nearer.app

import androidx.media3.common.util.UnstableApi

/**
 * Concrete GPU publisher for the bounded Media3 frame-selection session.
 *
 * The caller constructs and initializes this publisher on the graph's serialized GL thread,
 * with the same EGL context used by Media3's input texture producers. It performs no CPU
 * readback: the blend renderer writes to ping-pong GLES targets and the output pool copies
 * into a bounded producer-owned texture before notifying Media3.
 *
 * Capacity is checked before any input texture is sampled. Since all publish calls are
 * serialized on the GL thread, a free output slot cannot be stolen by another publisher
 * between this check and publish().
 */
@UnstableApi
internal class StudioGpuMedia3SelectionBlendPublisher(
    private val outputWidth: Int,
    private val outputHeight: Int,
    private val renderer: StudioGpuMedia3BlendRenderer,
    private val outputPool: StudioGpuMedia3OutputTexturePublisher,
    private val maxFrameTimestampSkewUs: Long = StudioGpuBlendPlanner.TIMESTAMP_TOLERANCE_US
) : StudioGpuMedia3SelectionBatchPublisher, AutoCloseable {
    private val ownerThreadId = Thread.currentThread().id
    private var initialized = false
    private var closed = false

    init {
        require(StudioGpuBlendPassRenderer.validateDimensions(outputWidth, outputHeight).isEmpty()) {
            StudioGpuBlendPassRenderer.validateDimensions(outputWidth, outputHeight).joinToString()
        }
        require(outputPool.configuredWidth == outputWidth && outputPool.configuredHeight == outputHeight) {
            "Renderer and Media3 output pool dimensions must match."
        }
        require(maxFrameTimestampSkewUs >= 0L) { "Maximum frame timestamp skew cannot be negative." }
    }

    /** Initialize both GL components on this object's owner thread and current EGL context. */
    fun initialize() {
        checkThread()
        check(!closed) { "Publisher is closed." }
        check(!initialized) { "Publisher is already initialized." }
        try {
            renderer.initialize(outputWidth, outputHeight)
            initialized = true
        } catch (failure: Throwable) {
            runCatching { renderer.close() }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }

    override fun hasOutputCapacity(): Boolean {
        checkThread()
        checkUsable()
        return outputPool.availableSlotCount() > 0
    }

    override fun renderAndPublish(
        batch: StudioGpuMedia3FrameSelectionBatch,
        layerConfigs: List<StudioGpuMedia3BlendLayerConfig>,
        leasesByToken: Map<Long, StudioGpuMedia3InputLease>
    ): StudioGpuMedia3SelectionPublishResult {
        checkThread()
        checkUsable()
        // This must remain a pre-render check. Returning back-pressure after rendering would
        // violate the session contract because input textures may already have been sampled.
        if (!hasOutputCapacity()) return StudioGpuMedia3SelectionPublishResult.OUTPUT_BACK_PRESSURE

        val legacyBatch = StudioGpuFrameBatch(
            presentationTimeUs = batch.presentationTimeUs,
            framesByInput = batch.framesByInput
        )
        val plan = StudioGpuMedia3BlendBatchPlanner.plan(
            batch = legacyBatch,
            configs = layerConfigs,
            leasesByToken = leasesByToken,
            outputWidth = outputWidth,
            outputHeight = outputHeight,
            maxFrameTimestampSkewUs = maxFrameTimestampSkewUs
        )
        require(plan.isValid) {
            "Invalid Studio GPU frame batch: ${plan.errors.joinToString(" ")}"
        }

        val renderedTextureId = renderer.render(plan.renderLayers)
        // A capacity slot was observed before rendering and all publication is GL-thread
        // serialized. A false result here indicates an ownership invariant violation; throw
        // so the session performs glFinish-based input-lease cleanup rather than retrying a
        // batch whose input textures have already been consumed.
        check(outputPool.publish(
            sourceTextureId = renderedTextureId,
            sourceWidth = outputWidth,
            sourceHeight = outputHeight,
            presentationTimeUs = batch.presentationTimeUs
        )) {
            "Studio output slot disappeared after a successful capacity check."
        }
        return StudioGpuMedia3SelectionPublishResult.PUBLISHED
    }

    override fun close() {
        if (closed) return
        checkThread()
        var failure: Throwable? = null
        try {
            renderer.close()
        } catch (caught: Throwable) {
            failure = caught
        }
        try {
            outputPool.close()
        } catch (caught: Throwable) {
            if (failure == null) failure = caught else failure.addSuppressed(caught)
        }
        closed = true
        failure?.let { throw it }
    }

    private fun checkUsable() {
        check(initialized) { "Publisher must be initialized before rendering." }
        check(!closed) { "Publisher is closed." }
    }

    private fun checkThread() {
        check(ownerThreadId == Thread.currentThread().id) {
            "Studio Media3 blend publisher must only be accessed from its initializing GL thread."
        }
    }
}
