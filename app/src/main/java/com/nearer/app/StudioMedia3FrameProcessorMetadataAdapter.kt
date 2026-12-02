package com.nearer.app

import androidx.media3.common.OverlaySettings
import androidx.media3.common.VideoCompositorSettings
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.DefaultGlFrameProcessor
import androidx.media3.effect.StaticOverlaySettings

/**
 * Reads the stable public metadata keys Media3 attaches to HardwareBufferFrames before invoking
 * a custom FrameProcessor. The sequence index is authoritative; never infer it from list order,
 * because audio-only sequences are omitted from the aggregated video frame list.
 */
@UnstableApi
internal object StudioMedia3FrameProcessorMetadataAdapter {
    fun layerConfig(
        metadata: Map<String, Any>,
        presentationTimeUs: Long,
        blendModeCodeForSequence: (sequenceIndex: Int) -> Int = { StudioGpuBlendModeCode.NORMAL }
    ): StudioGpuMedia3BlendLayerConfig {
        require(presentationTimeUs >= 0L) { "Frame presentation timestamp cannot be negative." }
        val sequenceIndex = metadata[DefaultGlFrameProcessor.KEY_COMPOSITION_SEQUENCE_INDEX] as? Int
            ?: error("Media3 frame metadata is missing its composition sequence index.")
        require(sequenceIndex >= 0) { "Composition sequence index cannot be negative." }

        val compositorSettings =
            metadata[DefaultGlFrameProcessor.KEY_COMPOSITOR_SETTINGS] as? VideoCompositorSettings
        val overlaySettings: OverlaySettings =
            compositorSettings?.getOverlaySettings(sequenceIndex, presentationTimeUs)
                ?: StaticOverlaySettings.Builder().build()
        val zIndex = (compositorSettings as? StudioMedia3VideoCompositorSettings)
            ?.zIndexFor(sequenceIndex)
            ?: StudioGpuMedia3ZOrder.defaultSourceOverZIndex(sequenceIndex)
        val blendModeCode = blendModeCodeForSequence(sequenceIndex)

        return StudioGpuMedia3BlendLayerConfig.fromOverlaySettings(
            inputId = sequenceIndex,
            zIndex = zIndex,
            overlaySettings = overlaySettings,
            blendModeCode = blendModeCode
        )
    }

    fun sequenceIndex(metadata: Map<String, Any>): Int =
        (metadata[DefaultGlFrameProcessor.KEY_COMPOSITION_SEQUENCE_INDEX] as? Int)
            ?.takeIf { it >= 0 }
            ?: error("Media3 frame metadata is missing a valid composition sequence index.")
}
