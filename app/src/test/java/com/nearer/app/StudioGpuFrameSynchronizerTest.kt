package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class StudioGpuFrameSynchronizerTest {
    private fun frame(input: Int, timeUs: Long, token: Long = timeUs + input * 100L) =
        StudioGpuQueuedFrame(input, timeUs, token)

    @Test fun emitsBatchWhenEveryInputIsWithinTimestampTolerance() {
        val sync = StudioGpuFrameSynchronizer(listOf(4, 2, 7))
        assertEquals(StudioGpuFrameOfferResult.ACCEPTED, sync.offer(frame(4, 1_000_000)))
        assertEquals(StudioGpuFrameOfferResult.ACCEPTED, sync.offer(frame(2, 1_000_800)))
        assertEquals(StudioGpuFrameOfferResult.ACCEPTED, sync.offer(frame(7, 999_100)))
        val result = sync.poll()
        assertNotNull(result.batch)
        assertEquals(1_000_000L, result.batch!!.presentationTimeUs)
        assertEquals(setOf(4, 2, 7), result.batch.framesByInput.keys)
        assertTrue(result.discardedTextureTokens.isEmpty())
    }

    @Test fun dropsOldSecondaryFramesBeforeMatching() {
        val sync = StudioGpuFrameSynchronizer(listOf(0, 1))
        sync.offer(frame(0, 2_000))
        sync.offer(frame(1, 100, 101))
        sync.offer(frame(1, 2_500, 102))
        val result = sync.poll()
        assertEquals(listOf(101L), result.discardedTextureTokens)
        assertEquals(2_000L, result.batch!!.presentationTimeUs)
        assertEquals(102L, result.batch.framesByInput.getValue(1).textureToken)
    }

    @Test fun dropsPrimaryFrameWhenSecondaryIsTooFarAhead() {
        val sync = StudioGpuFrameSynchronizer(listOf(0, 1))
        sync.offer(frame(0, 1_000, 10))
        sync.offer(frame(0, 2_000, 20))
        sync.offer(frame(1, 2_500, 30))
        val result = sync.poll()
        assertEquals(listOf(10L), result.discardedTextureTokens)
        assertEquals(2_000L, result.batch!!.presentationTimeUs)
        assertEquals(20L, result.batch.framesByInput.getValue(0).textureToken)
    }

    @Test fun waitsWithoutDiscardingPrimaryWhenSecondaryMayStillArrive() {
        val sync = StudioGpuFrameSynchronizer(listOf(0, 1))
        sync.offer(frame(0, 1_000))
        val result = sync.poll()
        assertNull(result.batch)
        assertTrue(result.discardedTextureTokens.isEmpty())
        assertEquals(1, sync.queuedFrameCount(0))
    }

    @Test fun appliesToleranceBoundaryInclusively() {
        val sync = StudioGpuFrameSynchronizer(listOf(0, 1), toleranceUs = 1_000)
        sync.offer(frame(0, 10_000))
        sync.offer(frame(1, 11_000))
        assertNotNull(sync.poll().batch)
    }

    @Test fun endedEmptyInputDrainsUnmatchablePrimaryFrames() {
        val sync = StudioGpuFrameSynchronizer(listOf(0, 1))
        sync.offer(frame(0, 1_000, 11))
        sync.offer(frame(0, 2_000, 12))
        sync.signalEndOfInput(1)
        val result = sync.poll()
        assertNull(result.batch)
        assertEquals(listOf(11L, 12L), result.discardedTextureTokens)
        assertEquals(0, sync.queuedFrameCount(0))
    }

    @Test fun rejectsUnknownEndedNonMonotonicAndBackpressuredOffers() {
        val sync = StudioGpuFrameSynchronizer(listOf(0, 1), maxQueuedFramesPerInput = 1)
        assertEquals(StudioGpuFrameOfferResult.UNKNOWN_INPUT, sync.offer(frame(9, 1)))
        assertEquals(StudioGpuFrameOfferResult.ACCEPTED, sync.offer(frame(0, 1)))
        assertEquals(StudioGpuFrameOfferResult.NON_MONOTONIC_TIMESTAMP, sync.offer(frame(0, 1)))
        assertEquals(StudioGpuFrameOfferResult.BACK_PRESSURE, sync.offer(frame(0, 2)))
        assertTrue(sync.signalEndOfInput(1))
        assertEquals(StudioGpuFrameOfferResult.INPUT_ENDED, sync.offer(frame(1, 1)))
    }

    @Test fun releaseReturnsEveryQueuedTokenExactlyOnceAndRejectsLaterOffers() {
        val sync = StudioGpuFrameSynchronizer(listOf(0, 1))
        sync.offer(frame(0, 1, 51))
        sync.offer(frame(1, 1, 61))
        assertEquals(setOf(51L, 61L), sync.release().toSet())
        assertTrue(sync.release().isEmpty())
        assertEquals(StudioGpuFrameOfferResult.UNKNOWN_INPUT, sync.offer(frame(0, 2)))
        assertNull(sync.poll().batch)
    }

    @Test fun resetClearsQueuesAndEndStateWithoutDisablingTheSynchronizer() {
        val sync = StudioGpuFrameSynchronizer(listOf(0, 1))
        sync.offer(frame(0, 1_000, 41))
        sync.signalEndOfInput(1)

        assertEquals(listOf(41L), sync.reset())
        assertEquals(0, sync.queuedFrameCount(0))
        assertEquals(StudioGpuFrameOfferResult.ACCEPTED, sync.offer(frame(0, 2_000, 42)))
        assertEquals(StudioGpuFrameOfferResult.ACCEPTED, sync.offer(frame(1, 2_000, 52)))
        assertEquals(2_000L, sync.poll().batch?.presentationTimeUs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDuplicateInputIds() {
        StudioGpuFrameSynchronizer(listOf(0, 0))
    }

    @Test fun supportsSingleInputCompositionWithoutWaitingForAnotherStream() {
        val sync = StudioGpuFrameSynchronizer(listOf(7))
        assertEquals(StudioGpuFrameOfferResult.ACCEPTED, sync.offer(frame(7, 12_000L, 77L)))
        val result = sync.poll()
        assertEquals(12_000L, result.batch?.presentationTimeUs)
        assertEquals(77L, result.batch?.framesByInput?.get(7)?.textureToken)
        assertTrue(result.discardedTextureTokens.isEmpty())
    }
}
