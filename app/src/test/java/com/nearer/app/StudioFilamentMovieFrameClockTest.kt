package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFilamentMovieFrameClockTest {
    @Test
    fun mapsExactThirtyFpsTimestampsToTheirFrameIndices() {
        assertEquals(0, StudioFilamentMovieFrameClock.frameIndexFor(0L, 1_000L, 30))
        assertEquals(1, StudioFilamentMovieFrameClock.frameIndexFor(33_333L, 1_000L, 30))
        assertEquals(15, StudioFilamentMovieFrameClock.frameIndexFor(500_000L, 1_000L, 30))
        assertEquals(29, StudioFilamentMovieFrameClock.frameIndexFor(966_666L, 1_000L, 30))
    }

    @Test
    fun clampsFinalPartialFrameAndLateCompositionTimestamps() {
        assertEquals(30, StudioFilamentMovieFrameClock.frameIndexFor(1_000_000L, 1_001L, 30))
        assertEquals(30, StudioFilamentMovieFrameClock.frameIndexFor(20_000_000L, 1_001L, 30))
    }

    @Test
    fun supportsAllEditorFrameRates() {
        assertEquals(23, StudioFilamentMovieFrameClock.frameIndexFor(958_333L, 1_000L, 24))
        assertEquals(59, StudioFilamentMovieFrameClock.frameIndexFor(983_333L, 1_000L, 60))
    }

    @Test
    fun rejectsNegativePtsInvalidDurationAndUnsupportedFrameRates() {
        assertTrue(runCatching {
            StudioFilamentMovieFrameClock.frameIndexFor(-1L, 1_000L, 30)
        }.isFailure)
        assertTrue(runCatching {
            StudioFilamentMovieFrameClock.frameIndexFor(0L, 0L, 30)
        }.isFailure)
        assertTrue(runCatching {
            StudioFilamentMovieFrameClock.frameIndexFor(0L, 1_000L, 120)
        }.isFailure)
    }
}
