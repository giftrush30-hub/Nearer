package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class StudioGpuBlendReferenceTest {
    private val tolerance = 0.0001f

    private fun assertColor(expected: StudioRgba, actual: StudioRgba) {
        assertEquals(expected.red, actual.red, tolerance)
        assertEquals(expected.green, actual.green, tolerance)
        assertEquals(expected.blue, actual.blue, tolerance)
        assertEquals(expected.alpha, actual.alpha, tolerance)
    }

    @Test
    fun transparentSourceLeavesBackdropUnchanged() {
        val backdrop = StudioRgba(0.2f, 0.4f, 0.6f, 1f)
        val source = StudioRgba(0.9f, 0.1f, 0.3f, 0f)
        assertColor(
            backdrop,
            StudioGpuBlendReference.composite(backdrop, source, 1f, StudioVisualBlendMode.SCREEN)
        )
    }

    @Test
    fun transparentBackdropRevealsSourceAndAppliesOpacity() {
        val source = StudioRgba(0.8f, 0.4f, 0.2f, 1f)
        assertColor(
            StudioRgba(0.8f, 0.4f, 0.2f, 0.25f),
            StudioGpuBlendReference.composite(
                StudioRgba(0f, 0f, 0f, 0f), source, 0.25f, StudioVisualBlendMode.MULTIPLY
            )
        )
    }

    @Test
    fun normalModeMatchesStraightAlphaSourceOver() {
        val result = StudioGpuBlendReference.composite(
            StudioRgba(0.2f, 0.4f, 0.6f, 1f),
            StudioRgba(0.8f, 0.2f, 0.4f, 1f),
            0.5f,
            StudioVisualBlendMode.NORMAL
        )
        assertColor(StudioRgba(0.5f, 0.3f, 0.5f, 1f), result)
    }

    @Test
    fun multiplyAndScreenMatchTheirChannelEquations() {
        val backdrop = StudioRgba(0.25f, 0.5f, 0.75f, 1f)
        val source = StudioRgba(0.8f, 0.4f, 0.2f, 1f)
        assertColor(
            StudioRgba(0.2f, 0.2f, 0.15f, 1f),
            StudioGpuBlendReference.composite(backdrop, source, 1f, StudioVisualBlendMode.MULTIPLY)
        )
        assertColor(
            StudioRgba(0.85f, 0.7f, 0.8f, 1f),
            StudioGpuBlendReference.composite(backdrop, source, 1f, StudioVisualBlendMode.SCREEN)
        )
    }

    @Test
    fun overlayUsesBackdropForItsBranchDecision() {
        val darkBackdrop = StudioRgba(0.25f, 0.25f, 0.25f, 1f)
        val lightBackdrop = StudioRgba(0.75f, 0.75f, 0.75f, 1f)
        val source = StudioRgba(0.8f, 0.8f, 0.8f, 1f)
        assertColor(
            StudioRgba(0.4f, 0.4f, 0.4f, 1f),
            StudioGpuBlendReference.composite(darkBackdrop, source, 1f, StudioVisualBlendMode.OVERLAY)
        )
        assertColor(
            StudioRgba(0.9f, 0.9f, 0.9f, 1f),
            StudioGpuBlendReference.composite(lightBackdrop, source, 1f, StudioVisualBlendMode.OVERLAY)
        )
    }

    @Test
    fun addDarkenAndLightenStayWithinNormalizedRange() {
        val backdrop = StudioRgba(0.3f, 0.7f, 0.5f, 1f)
        val source = StudioRgba(0.9f, 0.2f, 0.5f, 1f)
        assertColor(
            StudioRgba(1f, 0.9f, 1f, 1f),
            StudioGpuBlendReference.composite(backdrop, source, 1f, StudioVisualBlendMode.ADD)
        )
        assertColor(
            StudioRgba(0.3f, 0.2f, 0.5f, 1f),
            StudioGpuBlendReference.composite(backdrop, source, 1f, StudioVisualBlendMode.DARKEN)
        )
        assertColor(
            StudioRgba(0.9f, 0.7f, 0.5f, 1f),
            StudioGpuBlendReference.composite(backdrop, source, 1f, StudioVisualBlendMode.LIGHTEN)
        )
    }

    @Test
    fun rejectsNonFiniteOrOutOfRangePixelsAndOpacity() {
        val transparent = StudioRgba(0f, 0f, 0f, 0f)
        assertThrows(IllegalArgumentException::class.java) {
            StudioGpuBlendReference.composite(transparent, transparent, Float.NaN, StudioVisualBlendMode.NORMAL)
        }
        assertThrows(IllegalArgumentException::class.java) {
            StudioGpuBlendReference.composite(
                StudioRgba(1.1f, 0f, 0f, 1f), transparent, 1f, StudioVisualBlendMode.NORMAL
            )
        }
    }
}
