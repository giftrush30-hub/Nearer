package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioCompositorVisibilityPlannerTest {
    @Test fun visibilityWindowIncludesStartAndExcludesEnd() {
        val window = StudioCompositorVisibilityWindow(startUs = 2_000_000L, endUs = 5_000_000L)

        assertFalse(StudioCompositorVisibilityPlanner.isVisible(1_999_999L, window))
        assertTrue(StudioCompositorVisibilityPlanner.isVisible(2_000_000L, window))
        assertTrue(StudioCompositorVisibilityPlanner.isVisible(4_999_999L, window))
        assertFalse(StudioCompositorVisibilityPlanner.isVisible(5_000_000L, window))
    }

    @Test fun inputsWithoutAWindowRemainVisible() {
        assertEquals(
            1f,
            StudioCompositorVisibilityPlanner.alphaAt(7, 4_000_000L, emptyMap()),
            0f
        )
    }

    @Test fun configuredInputIsTransparentBeforeAndAfterItsTimelineWindow() {
        val windows = mapOf(
            3 to StudioCompositorVisibilityWindow(startUs = 1_500_000L, endUs = 4_500_000L)
        )

        assertEquals(0f, StudioCompositorVisibilityPlanner.alphaAt(3, 1_499_999L, windows), 0f)
        assertEquals(1f, StudioCompositorVisibilityPlanner.alphaAt(3, 1_500_000L, windows), 0f)
        assertEquals(1f, StudioCompositorVisibilityPlanner.alphaAt(3, 4_499_999L, windows), 0f)
        assertEquals(0f, StudioCompositorVisibilityPlanner.alphaAt(3, 4_500_000L, windows), 0f)
    }

    @Test fun invalidIntervalsAreRejected() {
        val errors = StudioCompositorVisibilityPlanner.validate(
            mapOf(
                1 to StudioCompositorVisibilityWindow(startUs = -1L, endUs = 2L),
                2 to StudioCompositorVisibilityWindow(startUs = 4L, endUs = 4L),
                -1 to StudioCompositorVisibilityWindow(startUs = 0L, endUs = 3L)
            )
        )

        assertEquals(3, errors.size)
    }

    @Test fun validMultipleLayerWindowsPassValidation() {
        val errors = StudioCompositorVisibilityPlanner.validate(
            mapOf(
                2 to StudioCompositorVisibilityWindow(0L, 3_000_000L),
                5 to StudioCompositorVisibilityWindow(3_000_000L, 8_000_000L)
            )
        )

        assertTrue(errors.isEmpty())
    }
}
