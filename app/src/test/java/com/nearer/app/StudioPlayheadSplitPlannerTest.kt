package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StudioPlayheadSplitPlannerTest {
    @Test fun mapsPlayheadIntoTrimmedSourceRange() {
        assertEquals(4_000L, StudioPlayheadSplitPlanner.sourceSplitTimeMs(5_000L, 7_000L, 1_000L, 9_000L, 1.5f))
    }

    @Test fun accountsForPlaybackSpeed() {
        assertEquals(5_000L, StudioPlayheadSplitPlanner.sourceSplitTimeMs(0L, 2_000L, 1_000L, 9_000L, 2f))
    }

    @Test fun rejectsPlayheadOutsideSelectedClipAndNearEitherEdge() {
        assertNull(StudioPlayheadSplitPlanner.sourceSplitTimeMs(2_000L, 2_000L, 0L, 4_000L, 1f))
        assertNull(StudioPlayheadSplitPlanner.sourceSplitTimeMs(2_000L, 2_400L, 0L, 4_000L, 1f))
        assertNull(StudioPlayheadSplitPlanner.sourceSplitTimeMs(2_000L, 5_600L, 0L, 4_000L, 1f))
    }

    @Test fun rejectsAPlayheadAfterTheClipAndArithmeticOverflow() {
        assertNull(StudioPlayheadSplitPlanner.sourceSplitTimeMs(0L, 10_000L, 0L, 4_000L, 1f))
        assertNull(StudioPlayheadSplitPlanner.sourceSplitTimeMs(0L, Long.MAX_VALUE, 0L, Long.MAX_VALUE, Float.MAX_VALUE))
    }

    @Test fun rejectsInvalidSourceRangesAndPlaybackSpeeds() {
        assertNull(StudioPlayheadSplitPlanner.sourceSplitTimeMs(0L, 1_000L, 5_000L, 4_000L, 1f))
        assertNull(StudioPlayheadSplitPlanner.sourceSplitTimeMs(0L, 1_000L, 0L, 4_000L, 0f))
        assertNull(StudioPlayheadSplitPlanner.sourceSplitTimeMs(0L, 1_000L, 0L, 4_000L, Float.NaN))
    }
}
