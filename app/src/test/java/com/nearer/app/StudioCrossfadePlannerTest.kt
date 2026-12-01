package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioCrossfadePlannerTest {
    @Test fun createsComplementaryOutgoingAndIncomingOpacityFrames() {
        val plan = StudioCrossfadePlanner.plan(4_000L, 3_000L, 600L, 30)
        assertTrue(plan.isValid)
        assertEquals(600L, plan.overlapMs)
        assertTrue(plan.frames.isNotEmpty())
        plan.frames.forEach {
            assertEquals(1f, it.outgoingOpacity + it.incomingOpacity, 0.0001f)
            assertTrue(it.outgoingOpacity in 0f..1f)
            assertTrue(it.incomingOpacity in 0f..1f)
        }
    }

    @Test fun overlapIsCappedToHalfOfTheShorterClip() {
        val plan = StudioCrossfadePlanner.plan(500L, 2_000L, 1_000L)
        assertEquals(250L, plan.overlapMs)
    }

    @Test fun rejectsInvalidDurationAndFrameRate() {
        assertTrue(StudioCrossfadePlanner.plan(0L, 2_000L, 300L).errors.isNotEmpty())
        assertTrue(StudioCrossfadePlanner.plan(2_000L, 2_000L, 300L, 120).errors.isNotEmpty())
    }
}
