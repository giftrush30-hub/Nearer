package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyInboxPeerPolicyTest {
    private val peerId = "23456789ABCD"

    @Test fun matchesStablePeerIdIgnoringLetterCaseAndOuterWhitespace() {
        assertTrue(NearbyInboxPeerPolicy.matches(" 23456789abcd ", peerId))
    }

    @Test fun doesNotMatchAnotherPeer() {
        assertFalse(NearbyInboxPeerPolicy.matches("23456789ABCE", peerId))
    }

    @Test fun rejectsInvalidRequestedIdentity() {
        assertFalse(NearbyInboxPeerPolicy.matches(peerId, "temporary-endpoint"))
    }

    @Test fun rejectsInvalidStoredIdentity() {
        assertFalse(NearbyInboxPeerPolicy.matches("temporary-endpoint", peerId))
    }
}
