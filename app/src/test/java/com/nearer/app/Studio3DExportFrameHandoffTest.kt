package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Studio3DExportFrameHandoffTest {
    private fun frame(index: Int, ptsUs: Long = index * 33_333L, texture: Int = index + 1) =
        Studio3DExportFrameToken(index, ptsUs, texture, 1280, 720)

    @Test fun capacityBoundsQueuedAndAcquiredFramesTogether() {
        val released = mutableListOf<Int>()
        val handoff = Studio3DExportFrameHandoff(2) { released += it.textureId }
        assertEquals(Studio3DFrameOfferResult.ACCEPTED, handoff.offer(frame(0)))
        val acquired = handoff.acquireNext()!!
        assertEquals(Studio3DFrameOfferResult.ACCEPTED, handoff.offer(frame(1)))
        assertEquals(Studio3DFrameOfferResult.BACK_PRESSURE, handoff.offer(frame(2)))
        assertEquals(2, handoff.outstandingFrameCount)
        acquired.close()
        assertEquals(listOf(1), released)
        assertEquals(Studio3DFrameOfferResult.ACCEPTED, handoff.offer(frame(2)))
        handoff.close()
        assertEquals(listOf(1, 2, 3), released)
    }

    @Test fun acquiredFramesAreDeliveredInFifoOrderWithExactTimestamps() {
        val handoff = Studio3DExportFrameHandoff(3) {}
        handoff.offer(frame(0, 0L))
        handoff.offer(frame(1, 33_333L))
        handoff.offer(frame(2, 66_666L))
        val leases = listOf(handoff.acquireNext()!!, handoff.acquireNext()!!, handoff.acquireNext()!!)
        assertEquals(listOf(0, 1, 2), leases.map { it.token.frameIndex })
        assertEquals(listOf(0L, 33_333L, 66_666L), leases.map { it.token.presentationTimeUs })
        leases.forEach { it.close() }
        handoff.close()
    }

    @Test fun leaseCloseIsIdempotentAndReleasesExactlyOnce() {
        val released = mutableListOf<Int>()
        val handoff = Studio3DExportFrameHandoff(1) { released += it.textureId }
        handoff.offer(frame(0))
        val lease = handoff.acquireNext()!!
        lease.close()
        lease.close()
        assertEquals(listOf(1), released)
        assertEquals(0, handoff.outstandingFrameCount)
        handoff.close()
    }

    @Test fun closingDrainsQueuedFramesButDoesNotPrematurelyReleaseAcquiredFrames() {
        val released = mutableListOf<Int>()
        val handoff = Studio3DExportFrameHandoff(2) { released += it.textureId }
        handoff.offer(frame(0))
        handoff.offer(frame(1))
        val acquired = handoff.acquireNext()!!
        handoff.close()
        assertEquals(listOf(2), released)
        assertEquals(1, handoff.outstandingFrameCount)
        assertNull(handoff.acquireNext())
        acquired.close()
        assertEquals(listOf(2, 1), released)
        assertEquals(0, handoff.outstandingFrameCount)
    }

    @Test fun rejectedBackPressureOfferKeepsTextureOwnershipWithCaller() {
        val released = mutableListOf<Int>()
        val handoff = Studio3DExportFrameHandoff(1) { released += it.textureId }
        handoff.offer(frame(0))
        assertEquals(Studio3DFrameOfferResult.BACK_PRESSURE, handoff.offer(frame(1)))
        assertTrue(released.isEmpty())
        handoff.close()
        assertEquals(listOf(1), released)
        assertFalse(released.contains(2))
    }

    @Test fun closeRejectsNewFramesWithoutTakingTheirOwnership() {
        val released = mutableListOf<Int>()
        val handoff = Studio3DExportFrameHandoff(1) { released += it.textureId }
        handoff.close()
        assertEquals(Studio3DFrameOfferResult.CLOSED, handoff.offer(frame(0)))
        assertTrue(released.isEmpty())
    }

    @Test fun rejectsNonMonotonicFrameIndicesAndPresentationTimestamps() {
        val handoff = Studio3DExportFrameHandoff(3) {}
        handoff.offer(frame(2, 66_666L))
        assertTrue(runCatching { handoff.offer(frame(2, 99_999L)) }.isFailure)
        assertTrue(runCatching { handoff.offer(frame(3, 66_666L)) }.isFailure)
        handoff.close()
    }

    @Test fun rejectsInvalidFrameMetadataAndCapacity() {
        assertTrue(runCatching { Studio3DExportFrameHandoff(0) {} }.isFailure)
        assertTrue(runCatching { Studio3DExportFrameHandoff(4) {} }.isFailure)
        val handoff = Studio3DExportFrameHandoff(1) {}
        assertTrue(runCatching { handoff.offer(frame(-1)) }.isFailure)
        assertTrue(runCatching { handoff.offer(frame(0, texture = 0)) }.isFailure)
        assertTrue(runCatching { handoff.offer(frame(0).copy(width = 0)) }.isFailure)
        handoff.close()
    }
}
