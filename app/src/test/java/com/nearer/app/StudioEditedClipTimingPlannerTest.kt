package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioEditedClipTimingPlannerTest {
    @Test fun trimsSourceDurationAndCalculatesTimelineDurationAtPlaybackSpeed() {
        val normal = StudioEditedClipTimingPlanner.plan(2_000L, 8_000L, 1f)!!
        assertEquals(6_000L, normal.sourceDurationMs)
        assertEquals(6_000_000L, normal.sourceDurationUs)
        assertEquals(6_000L, normal.timelineDurationMs)

        val fast = StudioEditedClipTimingPlanner.plan(2_000L, 8_000L, 2f)!!
        assertEquals(6_000L, fast.sourceDurationMs)
        assertEquals(6_000_000L, fast.sourceDurationUs)
        assertEquals(3_000L, fast.timelineDurationMs)

        val slow = StudioEditedClipTimingPlanner.plan(2_000L, 8_000L, 0.5f)!!
        assertEquals(12_000L, slow.timelineDurationMs)
    }

    @Test fun rejectsInvalidTrimAndPlaybackSpeed() {
        assertNull(StudioEditedClipTimingPlanner.plan(-1L, 1_000L, 1f))
        assertNull(StudioEditedClipTimingPlanner.plan(1_000L, 1_000L, 1f))
        assertNull(StudioEditedClipTimingPlanner.plan(0L, 86_400_001L, 1f))
        assertNull(StudioEditedClipTimingPlanner.plan(0L, 1_000L, Float.NaN))
        assertNull(StudioEditedClipTimingPlanner.plan(0L, 1_000L, 0.1f))
        assertNull(StudioEditedClipTimingPlanner.plan(0L, 1_000L, 5f))
    }

    @Test fun nonEmptySubMillisecondTimelineRemainsRepresentable() {
        val timing = StudioEditedClipTimingPlanner.plan(0L, 1L, 4f)!!
        assertTrue(timing.sourceDurationUs > 0L)
        assertEquals(1L, timing.timelineDurationMs)
    }
}
