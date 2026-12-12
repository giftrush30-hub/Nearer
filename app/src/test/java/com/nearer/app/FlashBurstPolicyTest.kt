package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashBurstPolicyTest {
    private val window = 120_000L

    @Test fun incrementsInsideWindowAndCapsAtTen() {
        assertEquals(2, FlashBurstPolicy.nextCount(1, 10_000L, 20_000L, window, 10))
        assertEquals(10, FlashBurstPolicy.nextCount(10, 20_000L, 30_000L, window, 10))
    }

    @Test fun startsANewBurstAtTheExactQuietWindowBoundary() {
        assertEquals(1, FlashBurstPolicy.nextCount(4, 10_000L, 130_000L, window, 10))
    }

    @Test fun clockRollbackStartsANewBurstInsteadOfMergingSignals() {
        assertEquals(1, FlashBurstPolicy.nextCount(3, 50_000L, 49_000L, window, 10))
    }

    @Test fun finalizesOnlyAfterACompleteQuietWindow() {
        assertFalse(FlashBurstPolicy.canFinalize(3, 10_000L, 129_999L, window))
        assertTrue(FlashBurstPolicy.canFinalize(3, 10_000L, 130_000L, window))
        assertEquals(1L, FlashBurstPolicy.remainingQuietMillis(10_000L, 129_999L, window))
        assertEquals(0L, FlashBurstPolicy.remainingQuietMillis(10_000L, 130_000L, window))
    }

    @Test fun emptyOrInvalidBurstsCannotBeFinalized() {
        assertFalse(FlashBurstPolicy.canFinalize(0, 10_000L, 200_000L, window))
        assertFalse(FlashBurstPolicy.canFinalize(2, 0L, 200_000L, window))
    }
}
