package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StudioMediaRelinkPolicyTest {
    @Test fun keepsOriginalTrimWhenReplacementIsLongEnough() {
        assertEquals(
            StudioRecoveredTrimWindow(1_000L, 7_000L),
            StudioMediaRelinkPolicy.trimWindow(1_000L, 7_000L, 10_000L)
        )
    }

    @Test fun clampsTrimWhenReplacementIsShorter() {
        assertEquals(
            StudioRecoveredTrimWindow(4_500L, 5_000L),
            StudioMediaRelinkPolicy.trimWindow(8_000L, 9_000L, 5_000L)
        )
    }

    @Test fun repairsInvalidOldTrimWithoutCreatingEmptyClip() {
        assertEquals(
            StudioRecoveredTrimWindow(0L, 500L),
            StudioMediaRelinkPolicy.trimWindow(-10L, -20L, 2_000L)
        )
    }

    @Test fun rejectsSourcesTooShortForTimeline() {
        assertNull(StudioMediaRelinkPolicy.trimWindow(0L, 500L, 500L))
        assertNull(StudioMediaRelinkPolicy.trimWindow(0L, 500L, 100L))
    }
}
