package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class StudioGpuMedia3FenceLeaseLedgerTest {
    @Test fun reusedSecondaryTextureStaysRetainedUntilEveryOutputFenceCompletes() {
        val ledger = StudioGpuMedia3FenceLeaseLedger()
        ledger.retain(listOf(10L, 20L))
        ledger.retain(listOf(11L, 20L))

        assertEquals(2, ledger.outstandingUseCount(20L))
        assertEquals(listOf(10L), ledger.complete(listOf(10L, 20L)))
        assertEquals(1, ledger.outstandingUseCount(20L))

        assertEquals(listOf(11L, 20L), ledger.complete(listOf(11L, 20L)))
        assertEquals(0, ledger.outstandingUseCount(20L))
    }

    @Test fun completingOneFenceDoesNotReleaseTokensStillUsedByAnotherBatch() {
        val ledger = StudioGpuMedia3FenceLeaseLedger()
        ledger.retain(listOf(1L, 3L))
        ledger.retain(listOf(2L, 3L))
        ledger.retain(listOf(2L, 4L))

        assertEquals(listOf(1L), ledger.complete(listOf(1L, 3L)))
        assertEquals(1, ledger.outstandingUseCount(3L))
        assertEquals(2, ledger.outstandingUseCount(2L))
        // Token 2 is still referenced by the third batch; token 3 has one read left.
        assertEquals(listOf(3L), ledger.complete(listOf(2L, 3L)))
        assertEquals(listOf(2L, 4L), ledger.complete(listOf(2L, 4L)))
    }

    @Test fun completionValidatesAllReferencesBeforeChangingAnyCount() {
        val ledger = StudioGpuMedia3FenceLeaseLedger()
        ledger.retain(listOf(5L, 6L))
        assertThrows(IllegalStateException::class.java) {
            ledger.complete(listOf(5L, 99L))
        }
        assertEquals(1, ledger.outstandingUseCount(5L))
        assertEquals(1, ledger.outstandingUseCount(6L))
    }

    @Test fun drainAllReturnsEachTrackedTokenOnce() {
        val ledger = StudioGpuMedia3FenceLeaseLedger()
        ledger.retain(listOf(7L, 8L))
        ledger.retain(listOf(7L, 9L))
        assertEquals(listOf(7L, 8L, 9L), ledger.drainAll())
        assertTrue(ledger.drainAll().isEmpty())
        assertEquals(0, ledger.outstandingUseCount(7L))
    }

    @Test fun rejectsDuplicateAndInvalidTokensWithoutPartialRetention() {
        val ledger = StudioGpuMedia3FenceLeaseLedger()
        assertThrows(IllegalArgumentException::class.java) { ledger.retain(listOf(1L, 1L)) }
        assertThrows(IllegalArgumentException::class.java) { ledger.retain(listOf(0L, 2L)) }
        assertEquals(0, ledger.outstandingUseCount(1L))
        assertEquals(0, ledger.outstandingUseCount(2L))
    }
}
