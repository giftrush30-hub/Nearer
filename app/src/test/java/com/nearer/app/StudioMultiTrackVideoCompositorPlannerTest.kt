package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMultiTrackVideoCompositorPlannerTest {
    private fun extraPlan(): StudioVideoSequencePlan = StudioVideoSequencePlan(
        inputs = listOf(
            StudioVideoSequenceInputPlan(
                inputId = 2, trackId = "overlay", itemId = "clip-a",
                sourceUri = "content://video/a", startUs = 2_000_000L,
                sourceInUs = 500_000L, sourceOutUs = 2_500_000L,
                durationUs = 2_000_000L, playbackSpeed = 1f, opacity = 0.6f, zIndex = 1
            )
        ),
        errors = emptyList()
    )

    @Test fun preservesBaseLayoutsAndPlacesOverlayAboveExistingBackgroundAndForeground() {
        val result = StudioMultiTrackVideoCompositorPlanner.build(
            baseInputCount = 2,
            baseLayouts = listOf(
                StudioCompositorLayerLayout(0, -1f, -1f, 1f, 1f, zIndex = 8),
                StudioCompositorLayerLayout(1, -1f, -1f, 1f, 1f, zIndex = 0)
            ),
            extraVideoPlan = extraPlan()
        )

        assertTrue(result.isValid)
        assertEquals(listOf(0, 1, 2), result.layouts.map { it.inputId })
        assertEquals(8, result.layouts[0].zIndex)
        assertEquals(0, result.layouts[1].zIndex)
        assertTrue(result.layouts[2].zIndex > 8)
        assertEquals(0.6f, result.layouts[2].opacity)
    }

    @Test fun fillsMissingBaseLayoutsWithoutChangingInputIds() {
        val result = StudioMultiTrackVideoCompositorPlanner.build(
            baseInputCount = 2,
            baseLayouts = emptyList(),
            extraVideoPlan = extraPlan()
        )

        assertTrue(result.isValid)
        assertEquals(listOf(0, 1, 2), result.layouts.map { it.inputId })
        assertTrue(result.layouts.all { it.left == -1f && it.right == 1f })
    }

    @Test fun createsExactVisibilityWindowFromTimelineStartAndTrimmedPlaybackDuration() {
        val result = StudioMultiTrackVideoCompositorPlanner.build(
            baseInputCount = 2,
            baseLayouts = emptyList(),
            extraVideoPlan = extraPlan()
        )

        assertEquals(
            StudioCompositorVisibilityWindow(2_000_000L, 4_000_000L),
            result.visibilityWindowsByInputId[2]
        )
    }

    @Test fun rejectsDuplicateBaseIdsAndInputOverflow() {
        val duplicate = StudioMultiTrackVideoCompositorPlanner.build(
            baseInputCount = 2,
            baseLayouts = listOf(
                StudioCompositorLayerLayout(0, -1f, -1f, 1f, 1f),
                StudioCompositorLayerLayout(0, -1f, -1f, 1f, 1f)
            ),
            extraVideoPlan = extraPlan()
        )
        assertFalse(duplicate.isValid)
        assertTrue(duplicate.errors.any { it.contains("duplicate") })

        val twoExtras = extraPlan().copy(
            inputs = listOf(
                extraPlan().inputs.single().copy(inputId = 31),
                extraPlan().inputs.single().copy(inputId = 32, itemId = "clip-b")
            )
        )
        val overflow = StudioMultiTrackVideoCompositorPlanner.build(
            baseInputCount = 31,
            baseLayouts = emptyList(),
            extraVideoPlan = twoExtras
        )
        assertFalse(overflow.isValid)
        assertTrue(overflow.errors.any { it.contains("32 visual-input limit") })
    }
}
