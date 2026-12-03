package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFinalMovieMuxProgressTest {
    @Test fun reportsFirstSampleThenThrottlesToQuarterSecond() {
        assertTrue(StudioFinalMovieMuxProgress.shouldReport(100L, Long.MIN_VALUE, 0L, 10_000_000L))
        assertFalse(StudioFinalMovieMuxProgress.shouldReport(200L, 100L, 100L, 10_000_000L))
        assertTrue(StudioFinalMovieMuxProgress.shouldReport(250_000_100L, 100L, 500_000L, 10_000_000L))
    }

    @Test fun alwaysReportsFinalTimestamp() {
        assertTrue(StudioFinalMovieMuxProgress.shouldReport(110L, 100L, 10_000_000L, 10_000_000L))
    }
}
