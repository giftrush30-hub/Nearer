package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class StudioGpuBlendPassRendererTest {
    @Test fun acceptsSafeOutputDimensions() {
        assertTrue(StudioGpuBlendPassRenderer.validateDimensions(1920, 1080).isEmpty())
        assertTrue(StudioGpuBlendPassRenderer.validateDimensions(3840, 2160).isEmpty())
    }

    @Test fun rejectsInvalidAndOversizedOutputDimensions() {
        assertTrue(StudioGpuBlendPassRenderer.validateDimensions(0, 1080).isNotEmpty())
        assertTrue(StudioGpuBlendPassRenderer.validateDimensions(-1, 10).isNotEmpty())
        assertTrue(StudioGpuBlendPassRenderer.validateDimensions(8192, 4096).isNotEmpty())
        assertTrue(StudioGpuBlendPassRenderer.validateDimensions(4096, 4096).isNotEmpty())
    }

    @Test fun acceptsSupportedTextureLayersAndModes() {
        val layers = listOf(
            StudioGpuBlendPassLayer(11),
            StudioGpuBlendPassLayer(12, 0.5f, StudioGpuBlendShaderProgram.MODE_MULTIPLY),
            StudioGpuBlendPassLayer(13, 1f, StudioGpuBlendShaderProgram.MODE_SCREEN)
        )
        assertTrue(StudioGpuBlendPassRenderer.validateLayerInputs(layers).isEmpty())
    }

    @Test fun rejectsEmptyLayerList() {
        assertTrue(StudioGpuBlendPassRenderer.validateLayerInputs(emptyList()).isNotEmpty())
    }

    @Test fun rejectsInvalidTextureIds() {
        assertTrue(StudioGpuBlendPassRenderer.validateLayerInputs(listOf(StudioGpuBlendPassLayer(0))).isNotEmpty())
        assertTrue(StudioGpuBlendPassRenderer.validateLayerInputs(listOf(StudioGpuBlendPassLayer(-4))).isNotEmpty())
    }

    @Test fun supportsMedia3AlphaScaleAboveOneAndRejectsNegativeOrNonFiniteValues() {
        assertTrue(
            StudioGpuBlendPassRenderer.validateLayerInputs(listOf(StudioGpuBlendPassLayer(1, 1.5f))).isEmpty()
        )
        listOf(-0.01f, Float.NaN, Float.POSITIVE_INFINITY).forEach { opacity ->
            assertTrue(
                "Opacity $opacity should be rejected",
                StudioGpuBlendPassRenderer.validateLayerInputs(listOf(StudioGpuBlendPassLayer(1, opacity))).isNotEmpty()
            )
        }
    }

    @Test fun rejectsMalformedLayerTransformationMatrices() {
        assertTrue(
            StudioGpuBlendPassRenderer.validateLayerInputs(
                listOf(StudioGpuBlendPassLayer(1, transformationMatrix = floatArrayOf(1f, 2f)))
            ).isNotEmpty()
        )
        val invalidMatrix = FloatArray(16).apply { this[0] = Float.NaN }
        assertTrue(
            StudioGpuBlendPassRenderer.validateLayerInputs(
                listOf(StudioGpuBlendPassLayer(1, transformationMatrix = invalidMatrix))
            ).isNotEmpty()
        )
    }

    @Test fun rejectsUnknownBlendMode() {
        assertTrue(
            StudioGpuBlendPassRenderer.validateLayerInputs(
                listOf(StudioGpuBlendPassLayer(1, 1f, 99))
            ).isNotEmpty()
        )
    }

    @Test fun rejectsMoreThanEightLayers() {
        val layers = (1..9).map { StudioGpuBlendPassLayer(it) }
        assertTrue(StudioGpuBlendPassRenderer.validateLayerInputs(layers).isNotEmpty())
    }
}
