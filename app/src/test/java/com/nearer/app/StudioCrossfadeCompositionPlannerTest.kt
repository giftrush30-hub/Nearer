package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioCrossfadeCompositionPlannerTest {
    @Test fun overlapsAdjacentClipsAndShortensTheMovie() {
        val plan = StudioCrossfadeCompositionPlanner.plan(listOf(4_000L, 3_000L), 600)
        val frameDurationUs = 1_000_000L / 30L
        val expectedOverlapUs = (600_000L / frameDurationUs) * frameDurationUs
        assertTrue(plan.isValid)
        assertEquals(2, plan.clips.size)
        assertEquals(4_000_000L - expectedOverlapUs, plan.clips[1].startUs)
        assertEquals(expectedOverlapUs, plan.transitions.single().durationUs)
        assertEquals(7_000_000L - expectedOverlapUs, plan.durationUs)
        assertEquals(0L, plan.transitions.single().durationUs % frameDurationUs)
    }

    @Test fun capsOverlapToHalfOfTheShorterClipAndAlignsToFrames() {
        val plan = StudioCrossfadeCompositionPlanner.plan(listOf(301L, 2_000L), 1_000, 30)
        assertTrue(plan.isValid)
        assertTrue(plan.transitions.single().durationUs <= 150_000L)
        assertEquals(0L, plan.transitions.single().durationUs % (1_000_000L / 30L))
    }

    @Test fun preventsThreeClipsFromSharingOneTransitionWindow() {
        val plan = StudioCrossfadeCompositionPlanner.plan(listOf(2_000L, 2_000L, 2_000L), 1_000)
        assertTrue(plan.isValid)
        assertTrue(plan.transitions[0].endUs <= plan.transitions[1].startUs)
    }

    @Test fun computesComplementaryLinearAlpha() {
        val plan = StudioCrossfadeCompositionPlanner.plan(listOf(2_000L, 2_000L), 500)
        val transition = plan.transitions.single()
        val time = transition.startUs + transition.durationUs / 2L
        assertEquals(0.5f, StudioCrossfadeCompositionPlanner.alphaAt(0, time, plan.transitions), 0.001f)
        assertEquals(1f, StudioCrossfadeCompositionPlanner.alphaAt(1, time, plan.transitions), 0f)
        assertEquals(1f, StudioCrossfadeCompositionPlanner.alphaAt(1, transition.endUs, plan.transitions), 0f)
    }

    @Test fun rejectsInvalidInputAndKeepsCutWhenDisabled() {
        assertFalse(StudioCrossfadeCompositionPlanner.plan(listOf(0L), 300).isValid)
        assertFalse(StudioCrossfadeCompositionPlanner.plan(listOf(1_000L), 300, 90).isValid)
        val cut = StudioCrossfadeCompositionPlanner.plan(listOf(1_000L, 1_000L), 500, enabled = false)
        assertTrue(cut.transitions.isEmpty())
        assertEquals(2_000_000L, cut.durationUs)
    }

    @Test fun rejectsClipDurationThatWouldOverflowMicrosecondConversion() {
        val plan = StudioCrossfadeCompositionPlanner.plan(listOf(Long.MAX_VALUE), 0)
        assertFalse(plan.isValid)
        assertTrue(plan.errors.any { it.contains("too large") })
        assertTrue(plan.clips.isEmpty())
    }

    @Test fun rejectsCombinedDurationThatWouldOverflowTimelineAccumulation() {
        val duration = Long.MAX_VALUE / 1_000L
        val plan = StudioCrossfadeCompositionPlanner.plan(listOf(duration, duration), 0)
        assertFalse(plan.isValid)
        assertTrue(plan.errors.any { it.contains("combined movie duration") })
        assertTrue(plan.clips.isEmpty())
    }
}
