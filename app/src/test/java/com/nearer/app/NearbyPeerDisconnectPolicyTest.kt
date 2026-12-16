package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyPeerDisconnectPolicyTest {
    private val peerA = "23456789ABCD"
    private val peerB = "23456789ABCE"

    @Test fun comparesStablePeerIdsAfterNormalization() {
        assertTrue(NearbyPeerDisconnectPolicy.isSamePeer(peerA.lowercase(), peerA))
        assertFalse(NearbyPeerDisconnectPolicy.isSamePeer(peerA, peerB))
        assertFalse(NearbyPeerDisconnectPolicy.isSamePeer("", peerA))
        assertFalse(NearbyPeerDisconnectPolicy.isSamePeer(peerA, null))
    }

    @Test fun onlyAuthenticatedFinalEndpointLossWithdrawsPeerWideState() {
        assertTrue(NearbyPeerDisconnectPolicy.shouldWithdrawPeerState(true, false))
        assertFalse(NearbyPeerDisconnectPolicy.shouldWithdrawPeerState(true, true))
        assertFalse(NearbyPeerDisconnectPolicy.shouldWithdrawPeerState(false, false))
        assertFalse(NearbyPeerDisconnectPolicy.shouldWithdrawPeerState(false, true))
    }

    @Test fun trustedReconnectChecksTheSpecificPeerNotAnyConnectedPeer() {
        val endpoints = mapOf("endpoint-a" to peerA)
        assertTrue(NearbyPeerDisconnectPolicy.hasConnectedEndpointForPeer(peerA, endpoints))
        assertFalse(NearbyPeerDisconnectPolicy.hasConnectedEndpointForPeer(peerB, endpoints))
        assertFalse(NearbyPeerDisconnectPolicy.hasConnectedEndpointForPeer("invalid", endpoints))
    }

    @Test fun oneEndpointLossDoesNotMarkPersonOfflineWhenAnotherAuthenticatedEndpointRemains() {
        val endpoints = mapOf("endpoint-a" to peerA, "endpoint-b" to peerA, "endpoint-c" to peerB)
        assertTrue(NearbyPeerDisconnectPolicy.hasOtherConnectedEndpoint("endpoint-a", peerA, endpoints))
        assertFalse(NearbyPeerDisconnectPolicy.hasOtherConnectedEndpoint("endpoint-b", peerA, mapOf("endpoint-b" to peerA)))
        assertFalse(NearbyPeerDisconnectPolicy.hasOtherConnectedEndpoint("endpoint-a", peerA, mapOf("endpoint-c" to peerB)))
        assertFalse(NearbyPeerDisconnectPolicy.hasOtherConnectedEndpoint("endpoint-a", "invalid", endpoints))
    }

    @Test fun selectedPeerResolvesOnlyToItsOwnConnectedEndpoint() {
        val endpoints = mapOf("endpoint-a" to peerA, "endpoint-b" to peerB)
        assertTrue(NearbyPeerDisconnectPolicy.endpointForPeer(peerA, endpoints) == "endpoint-a")
        assertTrue(NearbyPeerDisconnectPolicy.endpointForPeer(peerB, endpoints) == "endpoint-b")
        assertTrue(NearbyPeerDisconnectPolicy.endpointForPeer("23456789ABCF", endpoints) == null)
        assertTrue(NearbyPeerDisconnectPolicy.endpointForPeer(null, endpoints) == null)
    }

    @Test fun multipleEndpointsForOnePeerResolveDeterministically() {
        val endpoints = mapOf("endpoint-z" to peerA, "endpoint-a" to peerA, "endpoint-b" to peerB)
        assertTrue(NearbyPeerDisconnectPolicy.endpointForPeer(peerA, endpoints) == "endpoint-a")
    }

    @Test fun selectedPeerRouteCannotBorrowAnotherConnectedEndpoint() {
        val connected = setOf("endpoint-a", "endpoint-b")
        assertTrue(NearbyPeerDisconnectPolicy.isSelectedPeerDirectlyConnected(peerA, peerA, "endpoint-a", connected))
        assertFalse(NearbyPeerDisconnectPolicy.isSelectedPeerDirectlyConnected(peerB, peerA, "endpoint-a", connected))
        assertFalse(NearbyPeerDisconnectPolicy.isSelectedPeerDirectlyConnected("not-valid", peerA, "endpoint-a", connected))
        assertFalse(NearbyPeerDisconnectPolicy.isSelectedPeerDirectlyConnected(peerA, peerA, "endpoint-gone", connected))
        assertTrue(NearbyPeerDisconnectPolicy.isSelectedPeerDirectlyConnected(null, peerA, "endpoint-a", connected))
    }

    @Test fun hostGamePausesOnlyWhenAnActualRemotePlayerDisconnects() {
        assertTrue(NearbyPeerDisconnectPolicy.shouldPauseLudo(peerA, true, null, listOf(peerA, peerB)))
        assertFalse(NearbyPeerDisconnectPolicy.shouldPauseLudo("23456789ABCF", true, null, listOf(peerA, peerB)))
    }

    @Test fun guestGamePausesOnlyWhenItsHostDisconnects() {
        assertTrue(NearbyPeerDisconnectPolicy.shouldPauseLudo(peerA, false, peerA, emptyList()))
        assertFalse(NearbyPeerDisconnectPolicy.shouldPauseLudo(peerB, false, peerA, emptyList()))
    }

    @Test fun aDisconnectedUnrelatedPeerDoesNotClearAnIncomingInvite() {
        assertFalse(NearbyPeerDisconnectPolicy.isSamePeer(peerA, peerB))
        assertTrue(NearbyPeerDisconnectPolicy.isSamePeer(peerA, peerA))
    }
}
