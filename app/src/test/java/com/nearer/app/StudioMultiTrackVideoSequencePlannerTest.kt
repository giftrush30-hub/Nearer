package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMultiTrackVideoSequencePlannerTest {
    private fun lanePlan(): StudioMultiTrackVideoLanePlan {
        val project = StudioMultiTrackProject(
            tracks = listOf(
                StudioTimelineTrack("video-main", "Main", StudioTrackKind.VIDEO),
                StudioTimelineTrack("overlay-a", "Picture in picture", StudioTrackKind.VIDEO, items = listOf(
                    StudioTimelineItem("clip-b", "content://video/b", 3_000L, 500L, 2_500L, playbackSpeed = 2f, opacity = 0.65f),
                    StudioTimelineItem("clip-a", "content://video/a", 0L, 0L, 1_000L, opacity = 0.9f)
                )),
                StudioTimelineTrack("overlay-b", "Second overlay", StudioTrackKind.VIDEO, items = listOf(
                    StudioTimelineItem("clip-c", "content://video/c", 1_000L, 250L, 1_250L, opacity = 0.4f)
                ))
            ),
            durationMs = 4_000L
        )
        return StudioMultiTrackVideoLanePlanner.build(project)
    }

    @Test fun assignsStableInputIdsAndPreservesTimelineTrimSpeedAndOpacity() {
        val plan = StudioMultiTrackVideoSequencePlanner.build(
            lanePlan = lanePlan(),
            firstInputId = 2,
            existingInputCount = 2
        )

        assertTrue(plan.isValid)
        assertEquals(listOf(2, 3, 4), plan.inputs.map { it.inputId })
        assertEquals(listOf("clip-a", "clip-b", "clip-c"), plan.inputs.map { it.itemId })
        assertEquals(0L, plan.inputs[0].startUs)
        assertEquals(3_000_000L, plan.inputs[1].startUs)
        assertEquals(500_000L, plan.inputs[1].sourceInUs)
        assertEquals(2_500_000L, plan.inputs[1].sourceOutUs)
        assertEquals(1_000_000L, plan.inputs[1].durationUs)
        assertEquals(2f, plan.inputs[1].playbackSpeed)
        assertEquals(0.65f, plan.inputs[1].opacity)
    }

    @Test fun rejectsInputIdGapAndCompositionOverflow() {
        val gap = StudioMultiTrackVideoSequencePlanner.build(lanePlan(), firstInputId = 3, existingInputCount = 2)
        assertFalse(gap.isValid)
        assertTrue(gap.errors.any { it.contains("start immediately after") })

        val overflow = StudioMultiTrackVideoSequencePlanner.build(
            lanePlan(),
            firstInputId = 30,
            existingInputCount = 30
        )
        assertFalse(overflow.isValid)
        assertTrue(overflow.errors.any { it.contains("32 visual-input limit") })
    }

    @Test fun permitsEmptyPlanWithoutConsumingInputIds() {
        val empty = StudioMultiTrackVideoSequencePlanner.build(
            StudioMultiTrackVideoLanePlan(emptyList(), emptyList()),
            firstInputId = 32,
            existingInputCount = 32
        )
        assertTrue(empty.isValid)
        assertTrue(empty.isEmpty)
        assertEquals(0, empty.requiredInputCount)
    }
}
