package com.nearer.app

internal enum class StudioGpuMedia3PublishResult {
    PUBLISHED,
    OUTPUT_BACK_PRESSURE
}

/**
 * Joins the batch processor to Media3 output publication.
 * Must be called on the same GL executor used by the renderer, fence lifecycle and output pool.
 */
internal class StudioGpuMedia3FrameOutputPipeline(
    private val processor: StudioGpuMedia3BlendBatchProcessor,
    private val outputPool: StudioGpuMedia3OutputTexturePool,
    private val outputWidth: Int,
    private val outputHeight: Int
) {
    init {
        require(outputWidth > 0 && outputHeight > 0) { "Output dimensions must be positive." }
        require(processor.configuredWidth == outputWidth && processor.configuredHeight == outputHeight) {
            "Output pool dimensions must exactly match the configured GPU renderer."
        }
    }

    /**
     * Returns OUTPUT_BACK_PRESSURE without consuming the batch when no output slot is free.
     * Caller may retry that same batch after Media3 releases an output texture.
     */
    fun renderAndPublish(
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
