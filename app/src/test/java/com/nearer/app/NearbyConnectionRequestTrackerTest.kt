package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyConnectionRequestTrackerTest {
    private val peerA = "23456789ABCD"
    private val peerB = "23456789ABCE"

    @Test fun blocksDuplicateRequestsForTheSameEndpoint() {
        val tracker = NearbyConnectionRequestTracker()
        assertTrue(tracker.begin("endpoint-a", peerA))
        assertFalse(tracker.begin("endpoint-a", peerA))
        assertTrue(tracker.finish("endpoint-a"))
        assertTrue(tracker.begin("endpoint-a", peerA))
    }

    @Test fun blocksDifferentEndpointsForTheSameStablePeer() {
        val tracker = NearbyConnectionRequestTracker()
        assertTrue(tracker.begin("endpoint-a", peerA))
        assertFalse(tracker.begin("endpoint-b", peerA.lowercase()))
        assertTrue(tracker.finish("endpoint-a"))
        assertTrue(tracker.begin("endpoint-b", peerA))
    }

    @Test fun allowsRequestsToDifferentPeersAtTheSameTime() {
        val tracker = NearbyConnectionRequestTracker()
        assertTrue(tracker.begin("endpoint-a", peerA))
        assertTrue(tracker.begin("endpoint-b", peerB))
    }

    @Test fun invalidPeerIdsStillReceiveEndpointLevelDuplicateProtection() {
        val tracker = NearbyConnectionRequestTracker()
        assertTrue(tracker.begin("endpoint-a", "invalid"))
        assertFalse(tracker.begin("endpoint-a", "invalid"))
        assertTrue(tracker.begin("endpoint-b", "invalid"))
    }

    @Test fun requestTimeoutCannotExpireAnAcceptedHandshake() {
        val tracker = NearbyConnectionRequestTracker()
        assertTrue(tracker.begin("endpoint-a", peerA))
        tracker.markAccepted("endpoint-a")
        assertFalse(tracker.expire("endpoint-a"))
        assertTrue(tracker.finish("endpoint-a"))
    }

    @Test fun unacceptedRequestCanExpire() {
        val tracker = NearbyConnectionRequestTracker()
        assertTrue(tracker.begin("endpoint-a", peerA))
        assertTrue(tracker.expire("endpoint-a"))
        assertFalse(tracker.isPending("endpoint-a"))
    }

    @Test fun clearingReleasesAllPendingRequests() {
        val tracker = NearbyConnectionRequestTracker()
        assertTrue(tracker.begin("endpoint-a", peerA))
        tracker.clearAll()
        assertTrue(tracker.begin("endpoint-b", peerA))
    }
}
