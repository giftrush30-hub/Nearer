package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrustedPeerReconnectTrackerTest {
    @Test fun onlyTrustedValidPeersCanTriggerReconnect() {
        val tracker = TrustedPeerReconnectTracker()
        assertFalse(tracker.shouldRequest("endpoint-1", "ABC123", false, false))
        assertFalse(tracker.shouldRequest("endpoint-2", "not-an-id", true, false))
        assertFalse(tracker.shouldRequest("", "ABC123", true, false))
        assertTrue(tracker.shouldRequest("endpoint-3", "ABC123", true, false))
    }

    @Test fun discoveryLossDoesNotClearStablePeerCooldown() {
        val tracker = TrustedPeerReconnectTracker()
        assertTrue(tracker.shouldRequest("endpoint-1", "ABC123", true, false))
        assertFalse(tracker.shouldRequest("endpoint-1", "ABC123", true, false))
        tracker.clear("endpoint-1")
        assertFalse(tracker.shouldRequest("endpoint-2", "ABC123", true, false))
        tracker.clear("endpoint-2", authenticatedPeerId = "ABC123")
        assertTrue(tracker.shouldRequest("endpoint-3", "ABC123", true, false))
    }

    @Test fun reconnectAttemptsAreSuppressedAcrossDifferentEndpointsForTheSamePeer() {
        val tracker = TrustedPeerReconnectTracker(cooldownMs = 30_000L)
        assertTrue(tracker.shouldRequest("endpoint-1", "ABC123", true, false, nowMillis = 1_000L))
        tracker.clear("endpoint-1") // Discovery loss is not authenticated proof.
        assertFalse(tracker.shouldRequest("endpoint-2", "ABC123", true, false, nowMillis = 2_000L))
        assertTrue(tracker.shouldRequest("endpoint-2", "ABC123", true, false, nowMillis = 32_000L))
    }

    @Test fun onlyAuthenticatedPeerEventClearsStableIdentityCooldown() {
        val tracker = TrustedPeerReconnectTracker(cooldownMs = 30_000L)
        assertTrue(tracker.shouldRequest("endpoint-1", "ABC123", true, false, nowMillis = 1_000L))
        tracker.clear("endpoint-1", authenticatedPeerId = "ABC123")
        assertTrue(tracker.shouldRequest("endpoint-2", "ABC123", true, false, nowMillis = 2_000L))
    }

    @Test fun connectedPeerDoesNotStartAnotherAutomaticRequest() {
        val tracker = TrustedPeerReconnectTracker()
        assertFalse(tracker.shouldRequest("endpoint-1", "ABC123", true, true))
    }

    @Test fun separateEndpointsRemainIndependent() {
        val tracker = TrustedPeerReconnectTracker()
        assertTrue(tracker.shouldRequest("endpoint-1", "ABC123", true, false))
        assertTrue(tracker.shouldRequest("endpoint-2", "DEF456", true, false))
        tracker.clearAll()
        assertTrue(tracker.shouldRequest("endpoint-1", "ABC123", true, false))
    }
}
