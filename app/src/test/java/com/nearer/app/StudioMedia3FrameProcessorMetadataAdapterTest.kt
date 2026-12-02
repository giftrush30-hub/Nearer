package com.nearer.app

import androidx.media3.common.OverlaySettings
import androidx.media3.common.VideoCompositorSettings
import androidx.media3.common.util.Size
import androidx.media3.effect.StaticOverlaySettings
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StudioMedia3FrameProcessorMetadataAdapterTest {
    private val sequenceKey = StudioMedia3FrameProcessorMetadataAdapter.KEY_COMPOSITION_SEQUENCE_INDEX
    private val settingsKey = StudioMedia3FrameProcessorMetadataAdapter.KEY_COMPOSITOR_SETTINGS

    @Test fun usesPublicSequenceMetadataAndStudioOverlaySettings() {
        val settings = StudioMedia3VideoCompositorSettings(
            layouts = listOf(
                StudioCompositorLayerLayout(
                    inputId = 3,
                    left = -0.5f,
                    bottom = -0.25f,
                    right = 0.5f,
                    top = 0.75f,
                    rotationDegrees = 22f,
                    opacity = 0.65f,
                    zIndex = 8
                )
            )
        )
        val config = StudioMedia3FrameProcessorMetadataAdapter.layerConfig(
            metadata = mapOf(sequenceKey to 3, settingsKey to settings),
            presentationTimeUs = 1_500_000L,
            blendModeCodeForSequence = { StudioGpuBlendModeCode.MULTIPLY }
        )

        assertEquals(3, config.inputId)
        assertEquals(8, config.zIndex)
        assertEquals(StudioGpuBlendModeCode.MULTIPLY, config.blendModeCode)
        assertEquals(0.65f, config.opacity, 0.0001f)
        assertEquals(0f, config.transform.backgroundAnchorX, 0.0001f)
        assertEquals(0.25f, config.transform.backgroundAnchorY, 0.0001f)
        assertEquals(0.5f, config.transform.scaleX, 0.0001f)
        assertEquals(0.5f, config.transform.scaleY, 0.0001f)
        assertEquals(22f, config.transform.rotationDegrees, 0.0001f)
    }

    @Test fun defaultsToMedia3SequenceOrderWhenNoStudioSettingsArePresent() {
        val config = StudioMedia3FrameProcessorMetadataAdapter.layerConfig(
            metadata = mapOf(sequenceKey to 4),
            presentationTimeUs = 10L
        )
        assertEquals(4, config.inputId)
        assertEquals(-4, config.zIndex)
        assertEquals(StudioGpuBlendModeCode.NORMAL, config.blendModeCode)
        assertEquals(1f, config.opacity, 0.0001f)
    }

    @Test fun asksCompositorSettingsForOverlayAtExactFrameTimestamp() {
        var requestedInput = -1
        var requestedTimeUs = -1L
        val settings = object : VideoCompositorSettings {
            override fun getOutputSize(inputSizes: MutableList<Size>) = Size(1280, 720)
            override fun getOverlaySettings(inputId: Int, presentationTimeUs: Long): OverlaySettings {
                requestedInput = inputId
                requestedTimeUs = presentationTimeUs
                return StaticOverlaySettings.Builder().setAlphaScale(0.4f).build()
            }
        }
        val config = StudioMedia3FrameProcessorMetadataAdapter.layerConfig(
            metadata = mapOf(sequenceKey to 2, settingsKey to settings),
            presentationTimeUs = 987_654L
        )

        assertEquals(2, requestedInput)
        assertEquals(987_654L, requestedTimeUs)
        assertEquals(0.4f, config.opacity, 0.0001f)
    }

    @Test fun rejectsMissingOrNegativeSequenceIndexAndNegativeTimestamp() {
        assertThrows(IllegalStateException::class.java) {
            StudioMedia3FrameProcessorMetadataAdapter.layerConfig(emptyMap(), 0L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            StudioMedia3FrameProcessorMetadataAdapter.layerConfig(mapOf(sequenceKey to -1), 0L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            StudioMedia3FrameProcessorMetadataAdapter.layerConfig(mapOf(sequenceKey to 0), -1L)
        }
    }

    @Test fun rejectsNonIntegerSequenceMetadata() {
        assertThrows(IllegalStateException::class.java) {
            StudioMedia3FrameProcessorMetadataAdapter.sequenceIndex(mapOf(sequenceKey to "2"))
        }
    }
}
