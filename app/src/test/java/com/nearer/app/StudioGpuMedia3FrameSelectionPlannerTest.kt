package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class StudioGpuMedia3FrameSelectionPlannerTest {
    private fun frame(input: Int, timeUs: Long, token: Long) =
        StudioGpuQueuedFrame(input, timeUs, token)

    @Test fun usesPrimaryCadenceAndChoosesNearestSecondaryFrame() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 0, 10))
        planner.offer(frame(0, 33_333, 11))
        planner.offer(frame(1, 0, 20))
        planner.offer(frame(1, 16_667, 21))
        planner.offer(frame(1, 33_334, 22))

        val first = planner.poll().batch!!
        assertEquals(0L, first.presentationTimeUs)
        assertEquals(20L, first.framesByInput.getValue(1).textureToken)
        assertTrue(planner.completeBatch(first).containsAll(listOf(10L, 20L)))

        val second = planner.poll().batch!!
        assertEquals(33_333L, second.presentationTimeUs)
        assertEquals(22L, second.framesByInput.getValue(1).textureToken)
        assertTrue(planner.completeBatch(second).contains(11L))
    }

    @Test fun earlierSecondaryWinsAnEqualDistanceTie() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 100, 1))
        planner.offer(frame(1, 90, 2))
        planner.offer(frame(1, 110, 3))
        val batch = planner.poll().batch!!
        assertEquals(2L, batch.framesByInput.getValue(1).textureToken)
        planner.completeBatch(batch)
    }

    @Test fun waitsForFutureSecondaryLookaheadWhenOnlyOneFrameIsQueued() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 100, 1))
        planner.offer(frame(1, 90, 2))
        assertNull(planner.poll().batch)

        planner.offer(frame(1, 120, 3))
        val batch = planner.poll().batch!!
        assertEquals(2L, batch.framesByInput.getValue(1).textureToken)
        planner.completeBatch(batch)
    }

    @Test fun retainsAndReusesSecondaryFrameAcrossPrimaryOutputs() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 100, 1))
        planner.offer(frame(0, 200, 2))
        planner.offer(frame(1, 90, 3))
        planner.offer(frame(1, 150, 4))
        planner.offer(frame(1, 250, 5))

        val first = planner.poll().batch!!
        assertEquals(3L, first.framesByInput.getValue(1).textureToken)
        assertTrue(planner.completeBatch(first).contains(1L))

        val second = planner.poll().batch!!
        assertEquals(4L, second.framesByInput.getValue(1).textureToken)
        assertTrue(planner.completeBatch(second).contains(2L))
    }

    @Test fun retainsSelectedSecondaryUntilNoLongerQueuedAndAllGpuReadsFinish() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 100, 1))
        planner.offer(frame(0, 200, 2))
        planner.offer(frame(1, 90, 3))
        planner.offer(frame(1, 150, 4))
        planner.offer(frame(1, 250, 5))

        val first = planner.poll().batch!!
        assertEquals(3L, first.framesByInput.getValue(1).textureToken)
        // Completing the first render releases its selected 90us secondary, which is pruned
        assertTrue(planner.completeBatch(first).contains(1L))
        // against the next primary. The 150us and 250us frames remain queued.
        assertEquals(2, planner.queuedFrameCount(1))

        val second = planner.poll().batch!!
        assertEquals(4L, second.framesByInput.getValue(1).textureToken)
        assertTrue(planner.completeBatch(second).contains(2L))
    }

    @Test fun sameSecondaryTextureCanServeMultipleOutputsAndReleasesOnlyAfterLastFence() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 100, 1))
        planner.offer(frame(0, 120, 2))
        planner.offer(frame(1, 90, 3))
        planner.offer(frame(1, 200, 4))

        val first = planner.poll().batch!!
        val second = planner.poll().batch!!
        assertEquals(3L, first.framesByInput.getValue(1).textureToken)
        assertEquals(3L, second.framesByInput.getValue(1).textureToken)
        assertEquals(2, planner.inFlightUseCount(3))

        assertTrue(planner.completeBatch(first).contains(1L))
        assertEquals(1, planner.inFlightUseCount(3))
        try {
            planner.completeBatch(first)
            fail("A completed GPU batch must not decrement another batch's texture lease.")
        } catch (expected: IllegalStateException) {
            assertEquals(1, planner.inFlightUseCount(3))
        }
        assertTrue(planner.signalEndOfInput(0).contains(4L))
        assertFalse(planner.signalEndOfInput(0).contains(3L))

        assertEquals(listOf(2L, 3L), planner.completeBatch(second).sorted())
    }


    @Test fun forgedBatchPayloadCannotReleaseAnotherOutputTextureLease() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 100, 1))
        planner.offer(frame(0, 120, 2))
        planner.offer(frame(1, 90, 3))
        planner.offer(frame(1, 200, 4))

        val first = planner.poll().batch!!
        val second = planner.poll().batch!!
        assertEquals(2, planner.inFlightUseCount(3))

        val forged = first.copy(framesByInput = mapOf(0 to first.framesByInput.getValue(0)))
        try {
            planner.completeBatch(forged)
            fail("A batch with a modified frame map must not complete GPU reads.")
        } catch (expected: IllegalStateException) {
            assertEquals(2, planner.inFlightUseCount(3))
        }

        // Mark the still-queued reused secondary for release; it must remain retained
        // until both already-submitted GPU reads have completed.
        assertEquals(listOf(4L), planner.release())
        assertTrue(planner.completeBatch(first).contains(1L))
        assertEquals(1, planner.inFlightUseCount(3))
        assertEquals(listOf(2L, 3L), planner.completeBatch(second).sorted())
    }

    @Test fun prunesSecondaryFramesAgainstNextPrimaryAndDefersSelectedTextureRelease() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 100, 1))
        planner.offer(frame(0, 200, 2))
        planner.offer(frame(1, 90, 3))
        planner.offer(frame(1, 150, 4))
        planner.offer(frame(1, 250, 5))

        val first = planner.poll().batch!!
        assertEquals(3L, first.framesByInput.getValue(1).textureToken)
        // The next primary is at 200us, so 90us is now obsolete in the queue.
        assertEquals(2, planner.queuedFrameCount(1))
        // It is still sampled by the in-flight output and cannot be released yet.
        assertEquals(1, planner.inFlightUseCount(3))
        val released = planner.completeBatch(first)
        assertTrue(released.containsAll(listOf(1L, 3L)))
        assertEquals(0, planner.inFlightUseCount(3))
    }

    @Test fun outputBackPressureDoesNotConsumeAnyInputFrames() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 100, 1))
        planner.offer(frame(1, 90, 2))
        planner.offer(frame(1, 110, 3))
        assertNull(planner.poll(outputSlotAvailable = false).batch)
        assertEquals(1, planner.queuedFrameCount(0))
        assertEquals(2, planner.queuedFrameCount(1))
        assertNotNull(planner.poll().batch)
    }

    @Test fun endedSecondaryCanUseItsLastQueuedFrameWithoutFutureLookahead() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 500, 1))
        planner.offer(frame(1, 400, 2))
        assertTrue(planner.signalEndOfInput(1).isEmpty())
        val batch = planner.poll().batch!!
        assertEquals(2L, batch.framesByInput.getValue(1).textureToken)
        planner.completeBatch(batch)
    }

    @Test fun queuePruningKeepsTheLastSecondaryFrameBeforeNextPrimary() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(1, 10, 11))
        planner.offer(frame(1, 20, 12))
        planner.offer(frame(1, 30, 13))
        planner.offer(frame(1, 40, 14))
        planner.offer(frame(0, 25, 1))
        assertEquals(3, planner.queuedFrameCount(1))
        val batch = planner.poll().batch!!
        assertEquals(12L, batch.framesByInput.getValue(1).textureToken)
        assertTrue(planner.completeBatch(batch).contains(1L))
    }

    @Test fun primaryEndReleasesSecondaryQueueAfterPrimaryFramesAreConsumed() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 100, 1))
        planner.offer(frame(1, 90, 2))
        planner.offer(frame(1, 120, 3))
        val batch = planner.poll().batch!!
        planner.completeBatch(batch)
        val released = planner.signalEndOfInput(0)
        assertTrue(released.contains(2L) || released.contains(3L))
        assertEquals(0, planner.queuedFrameCount(1))
    }

    @Test fun resetDefersReleaseOfInFlightTextureUntilBatchCompletes() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 100, 1))
        planner.offer(frame(1, 90, 2))
        planner.offer(frame(1, 120, 3))
        val batch = planner.poll().batch!!
        val releasedByReset = planner.reset()
        assertFalse(releasedByReset.contains(1L))
        assertFalse(releasedByReset.contains(2L))
        assertTrue(releasedByReset.contains(3L))
        val releasedAfterGpuCompletion = planner.completeBatch(batch)
        assertTrue(releasedAfterGpuCompletion.containsAll(listOf(1L, 2L)))
    }

    @Test fun rejectsInvalidDuplicateAndNonMonotonicFramesAndBoundsQueues() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1), maxQueuedFramesPerInput = 2)
        assertEquals(StudioGpuMedia3FrameOfferResult.UNKNOWN_INPUT, planner.offer(frame(2, 1, 1)))
        assertEquals(StudioGpuMedia3FrameOfferResult.DUPLICATE_TEXTURE_TOKEN, planner.offer(frame(0, 1, 0)))
        assertEquals(StudioGpuMedia3FrameOfferResult.ACCEPTED, planner.offer(frame(0, 1, 1)))
        assertEquals(StudioGpuMedia3FrameOfferResult.DUPLICATE_TEXTURE_TOKEN, planner.offer(frame(1, 1, 1)))
        assertEquals(StudioGpuMedia3FrameOfferResult.NON_MONOTONIC_TIMESTAMP, planner.offer(frame(0, 1, 2)))
        assertEquals(StudioGpuMedia3FrameOfferResult.ACCEPTED, planner.offer(frame(0, 2, 2)))
        assertEquals(StudioGpuMedia3FrameOfferResult.BACK_PRESSURE, planner.offer(frame(0, 3, 3)))
    }

    @Test fun releaseWaitsForInFlightReadsAndRejectsNewOffers() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0))
        planner.offer(frame(0, 10, 1))
        val batch = planner.poll().batch!!
        assertTrue(planner.release().isEmpty())
        assertEquals(StudioGpuMedia3FrameOfferResult.UNKNOWN_INPUT, planner.offer(frame(0, 20, 2)))
        assertEquals(listOf(1L), planner.completeBatch(batch))
        assertTrue(planner.release().isEmpty())
    }

    @Test fun waitsWhenQueuedSecondaryFramesAreAllBeforePrimaryAndNoFutureLookaheadExists() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 300, 1))
        planner.offer(frame(1, 100, 2))
        planner.offer(frame(1, 200, 3))
        assertNull(planner.poll().batch)
        planner.offer(frame(1, 400, 4))
        val batch = planner.poll().batch!!
        assertEquals(3L, batch.framesByInput.getValue(1).textureToken)
        planner.completeBatch(batch)
    }

    @Test fun supportsTwentyFourAgainstThirtyFramesPerSecondWithoutOneMillisecondMatching() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        // Primary is approximately 24 fps; overlay is 30 fps.
        planner.offer(frame(0, 0, 1))
        planner.offer(frame(0, 41_667, 2))
        planner.offer(frame(1, 0, 11))
        planner.offer(frame(1, 33_333, 12))
        planner.offer(frame(1, 66_667, 13))
        val first = planner.poll().batch!!
        assertEquals(11L, first.framesByInput.getValue(1).textureToken)
        planner.completeBatch(first)
        val second = planner.poll().batch!!
        assertEquals(12L, second.framesByInput.getValue(1).textureToken)
        planner.completeBatch(second)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDuplicateInputIds() {
        StudioGpuMedia3FrameSelectionPlanner(listOf(0, 0))
    }

    @Test fun releaseWaitsForEveryInFlightReadBeforeReturningReusedSecondaryTexture() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 100, 1))
        planner.offer(frame(0, 120, 2))
        planner.offer(frame(1, 90, 3))
        planner.offer(frame(1, 200, 4))

        val first = planner.poll().batch!!
        val second = planner.poll().batch!!
        assertEquals(3L, first.framesByInput.getValue(1).textureToken)
        assertEquals(3L, second.framesByInput.getValue(1).textureToken)
        assertEquals(2, planner.inFlightUseCount(3))

        // Teardown may release the unused queued texture, but not a texture still sampled
        // by either outstanding output. Repeated release must be harmless.
        assertEquals(listOf(4L), planner.release())
        assertTrue(planner.release().isEmpty())
        assertEquals(2, planner.inFlightUseCount(3))
        assertEquals(StudioGpuMedia3FrameOfferResult.UNKNOWN_INPUT, planner.offer(frame(0, 140, 5)))
        assertEquals(listOf(1L), planner.completeBatch(first))
        assertEquals(1, planner.inFlightUseCount(3))
        assertEquals(listOf(2L, 3L), planner.completeBatch(second).sorted())
        assertEquals(0, planner.inFlightUseCount(3))
    }

    @Test fun endedSecondaryWithNoFramesReleasesImpossiblePrimaryOutputs() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 100, 1))
        planner.offer(frame(0, 200, 2))

        assertTrue(planner.signalEndOfInput(1).isEmpty())
        val poll = planner.poll()
        assertNull(poll.batch)
        assertEquals(listOf(1L, 2L), poll.releasedTextureTokens.sorted())
        assertEquals(0, planner.queuedFrameCount(0))
        assertEquals(0, planner.queuedFrameCount(1))
    }

    @Test fun choosesNearestFrameWhenTimestampDistanceReachesLongMaxValue() {
        val planner = StudioGpuMedia3FrameSelectionPlanner(listOf(0, 1))
        planner.offer(frame(0, 0L, 1L))
        planner.offer(frame(1, Long.MAX_VALUE, 2L))
        planner.signalEndOfInput(1)
        val selected = planner.poll().batch
        assertNotNull(selected)
        assertEquals(Long.MAX_VALUE, selected!!.framesByInput.getValue(1).presentationTimeUs)
        planner.completeBatch(selected)
    }

}
