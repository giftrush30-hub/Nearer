package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatDirectRoutePolicyTest {
    @Test
    fun selectedPeerMustMatchConnectedPeer() {
        assertTrue(ChatDirectRoutePolicy.canUseConnectedDirectRoute(true, "peer-a", "peer-a", true))
        assertFalse(ChatDirectRoutePolicy.canUseConnectedDirectRoute(true, "peer-a", "peer-b", true))
    }

    @Test
    fun savedButUnavailablePeerCannotBorrowAnotherPeersConnection() {
        assertFalse(ChatDirectRoutePolicy.canUseConnectedDirectRoute(true, "saved-peer", "connected-peer", null))
        assertFalse(ChatDirectRoutePolicy.canUseConnectedDirectRoute(true, "saved-peer", null, null))
    }

    @Test
    fun remoteOrRelayedPeerCannotUseDirectAttachmentRoute() {
        assertFalse(ChatDirectRoutePolicy.canUseConnectedDirectRoute(true, "peer-a", "peer-a", false))
    }

    @Test
    fun inboxWithoutSelectedPeerCanUseTheActiveDirectConnection() {
        assertTrue(ChatDirectRoutePolicy.canUseConnectedDirectRoute(true, null, "peer-a", null))
        assertFalse(ChatDirectRoutePolicy.canUseConnectedDirectRoute(true, null, null, null))
    }

    @Test
    fun unavailableConnectionNeverEnablesDirectRoute() {
        assertFalse(ChatDirectRoutePolicy.canUseConnectedDirectRoute(false, "peer-a", "peer-a", true))
    }

    @Test
    fun peerIdsAreTrimmedBeforeComparison() {
        assertTrue(ChatDirectRoutePolicy.canUseConnectedDirectRoute(true, " peer-a ", "peer-a", true))
    }
}
