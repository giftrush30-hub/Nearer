package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMotionTrackFrameSamplerTest {
    @Test fun keepsTheFrameCountWithinTheTrackerLimit() {
        val interval = StudioMotionTrackFrameSampler.frameIntervalMs(127_000L)
        assertEquals(1_000L, interval)
        assertEquals(128, (127_000L / interval + 1L).toInt())
    }

    @Test fun spreadsSamplesAcrossShortAndLongClips() {
        assertEquals(33L, StudioMotionTrackFrameSampler.frameIntervalMs(1_000L))
        assertTrue(StudioMotionTrackFrameSampler.frameIntervalMs(30_000L) >= 33L)
        assertTrue(StudioMotionTrackFrameSampler.frameIntervalMs(127_000L) <= 1_000L)
    }

    @Test fun rejectsSectionsThatAreTooShortOrTooLong() {
        assertTrue(runCatching { StudioMotionTrackFrameSampler.frameIntervalMs(999L) }.isFailure)
        assertTrue(runCatching { StudioMotionTrackFrameSampler.frameIntervalMs(127_001L) }.isFailure)
    }
}
