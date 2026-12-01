package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioPhotoMotionPlannerTest {
    @Test fun startsAndEndsAtConfiguredKenBurnsKeyframes() {
        val plan = StudioPhotoMotionPlanner.kenBurnsZoomIn(5_000L)
        val start = plan.frameAt(0L)
        val end = plan.frameAt(plan.durationUs)
        assertEquals(1.04f, start.scale, 0.0001f)
        assertEquals(-0.035f, start.offsetX, 0.0001f)
        assertEquals(0.015f, start.offsetY, 0.0001f)
        assertEquals(1.16f, end.scale, 0.0001f)
        assertEquals(0.035f, end.offsetX, 0.0001f)
        assertEquals(-0.015f, end.offsetY, 0.0001f)
    }

    @Test fun smoothstepMotionIsMonotonicAndClampedOutsideTheClip() {
        val plan = StudioPhotoMotionPlanner.kenBurnsZoomIn(4_000L)
        val before = plan.frameAt(-1L)
        val middle = plan.frameAt(2_000_000L)
        val after = plan.frameAt(plan.durationUs + 1L)
        assertEquals(plan.frameAt(0L), before)
        assertEquals(plan.frameAt(plan.durationUs), after)
        assertTrue(middle.scale > before.scale && middle.scale < after.scale)
        assertTrue(middle.offsetX > before.offsetX && middle.offsetX < after.offsetX)
    }

    @Test fun rejectsInvalidPhotoDurations() {
        assertTrue(runCatching { StudioPhotoMotionPlanner.kenBurnsZoomIn(0L) }.isFailure)
        assertTrue(runCatching { StudioPhotoMotionPlanner.kenBurnsZoomIn(86_400_001L) }.isFailure)
    }
}
