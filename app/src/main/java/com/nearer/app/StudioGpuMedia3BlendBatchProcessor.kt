package com.nearer.app

import androidx.media3.common.util.UnstableApi

internal data class StudioGpuMedia3RenderedBatch(
    val presentationTimeUs: Long,
    val outputTextureId: Int,
    val consumedTextureTokens: List<Long>
)

/**
 * Executes one synchronized Media3 batch through producer-fence waits, the shared GLES
 * blend renderer, and a consumer fence. Output publication remains the graph's responsibility.
 */
@UnstableApi
internal class StudioGpuMedia3BlendBatchProcessor(
    private val leases: StudioGpuMedia3LeaseRegistry,
    private val fences: StudioGpuMedia3FenceLifecycle,
    private val renderer: StudioGpuBlendPassRenderer
) {
    val configuredWidth: Int get() = renderer.configuredWidth
    val configuredHeight: Int get() = renderer.configuredHeight

    fun render(
        batch: StudioGpuFrameBatch,
        layerConfigs: List<StudioGpuMedia3BlendLayerConfig>
    ): StudioGpuMedia3RenderedBatch {
        val batchTokens = batch.framesByInput.values.map { it.textureToken }.distinct()
        try {
            val leasesByToken = batch.framesByInput.values.associate { frame ->
                frame.textureToken to (leases.get(frame.textureToken)
                    ?: error("Missing Media3 texture lease for token ${frame.textureToken}."))
            }
            val plan = StudioGpuMedia3BlendBatchPlanner.plan(
                batch, layerConfigs, leasesByToken,
                outputWidth = renderer.configuredWidth,
                outputHeight = renderer.configuredHeight
            )
            require(plan.isValid) { plan.errors.joinToString(" ") }

            plan.layers.forEach { layer ->
                val lease = checkNotNull(leasesByToken[layer.textureToken])
                val fence = lease.takeProducerSyncObject()
                check(fence == layer.producerSyncObject) {
                    "Producer fence ownership changed while planning input " + layer.inputId + "."
                }
                fence?.let(fences::awaitProducerWrite)
            }
            val outputTextureId = renderer.render(plan.renderLayers)
            fences.fenceConsumedInputs(plan.textureTokens)
            return StudioGpuMedia3RenderedBatch(
                presentationTimeUs = plan.presentationTimeUs,
                outputTextureId = outputTextureId,
                consumedTextureTokens = plan.textureTokens
            )
        } catch (failure: Throwable) {
            try {
                fences.finishAndReleaseTokens(batchTokens)
            } catch (cleanupFailure: Throwable) {
                failure.addSuppressed(cleanupFailure)
            }
            throw failure
        }
    }
}
