package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class StudioMovieFrameRateResolverTest {
    @Test
    fun preservesSupportedSourceFrameRates() {
        assertEquals(24, StudioMovieFrameRateResolver.normalize(24))
        assertEquals(30, StudioMovieFrameRateResolver.normalize(30))
        assertEquals(60, StudioMovieFrameRateResolver.normalize(60))
    }

    @Test
    fun clampsOutOfRangeRatesToSupportedAnimationClockBounds() {
        assertEquals(24, StudioMovieFrameRateResolver.normalize(12))
        assertEquals(60, StudioMovieFrameRateResolver.normalize(120))
    }

    @Test
    fun usesThirtyFpsWhenSourceRateIsUnavailableOrInvalid() {
        assertEquals(30, StudioMovieFrameRateResolver.normalize(null))
        assertEquals(30, StudioMovieFrameRateResolver.normalize(0))
        assertEquals(30, StudioMovieFrameRateResolver.normalize(-1))
    }
}
