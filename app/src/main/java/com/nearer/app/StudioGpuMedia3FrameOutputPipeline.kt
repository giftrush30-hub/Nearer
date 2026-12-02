package com.nearer.app

import androidx.media3.common.util.UnstableApi

internal enum class StudioGpuMedia3PublishResult {
    PUBLISHED,
    OUTPUT_BACK_PRESSURE
}

/**
 * Joins the batch processor to Media3 output publication.
 * Must be called on the same GL executor used by the renderer, fence lifecycle and output pool.
 */
@UnstableApi
internal class StudioGpuMedia3FrameOutputPipeline(
    private val processor: StudioGpuMedia3BlendBatchProcessor,
    private val outputPool: StudioGpuMedia3OutputTexturePool,
    private val outputWidth: Int,
    private val outputHeight: Int
) : StudioGpuMedia3BatchPublisher {
    init {
        val memoryErrors = StudioGpuMedia3PipelineMemoryPolicy.validate(
            outputWidth, outputHeight, outputPool.configuredCapacity
        )
        require(memoryErrors.isEmpty()) { memoryErrors.joinToString() }
        require(outputWidth == outputPool.configuredWidth && outputHeight == outputPool.configuredHeight) {
            "Output pool dimensions must match the requested pipeline output size."
        }
        require(processor.configuredWidth == outputWidth && processor.configuredHeight == outputHeight) {
            "Output pool dimensions must exactly match the configured GPU renderer."
        }
    }

    /**
     * Returns OUTPUT_BACK_PRESSURE without consuming the batch when no output slot is free.
     * Caller may retry that same batch after Media3 releases an output texture.
     */
    override fun renderAndPublish(
        batch: StudioGpuFrameBatch,
        layerConfigs: List<StudioGpuMedia3BlendLayerConfig>
    ): StudioGpuMedia3PublishResult {
        if (outputPool.availableSlotCount() == 0) {
            return StudioGpuMedia3PublishResult.OUTPUT_BACK_PRESSURE
        }
        val rendered = processor.render(batch, layerConfigs)
        check(
            outputPool.publish(
                rendered.outputTextureId,
                outputWidth,
                outputHeight,
                rendered.presentationTimeUs
            )
        ) {
            "Output pool became unavailable after the batch was rendered; GL executor serialization was violated."
        }
        return StudioGpuMedia3PublishResult.PUBLISHED
    }
}
