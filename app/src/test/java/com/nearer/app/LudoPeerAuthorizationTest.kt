package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LudoPeerAuthorizationTest {
    @Test fun stableIdentityWinsOverDisplayName() {
        assertTrue(LudoPeerAuthorization.matches("peer-a", "peer-a", "Alex", "Alex", false))
        assertFalse(LudoPeerAuthorization.matches("peer-a", "peer-b", "Alex", "Alex", true))
    }

    @Test fun knownIdentityNeverFallsBackToMatchingName() {
        assertFalse(LudoPeerAuthorization.matches("peer-a", "", "Alex", "Alex", true))
    }

    @Test fun legacyNameFallbackRequiresBothIdsToBeAbsent() {
        assertTrue(LudoPeerAuthorization.matches("", "", "Alex", "Alex", true))
        assertFalse(LudoPeerAuthorization.matches("", "peer-a", "Alex", "Alex", true))
        assertFalse(LudoPeerAuthorization.matches("", "", "Alex", "Alex", false))
    }

    @Test fun sameDisplayNamePeersResolveByStableId() {
        val names = mapOf(LudoColor.RED to "Alex", LudoColor.BLUE to "Alex")
        val ids = mapOf(LudoColor.RED to "peer-a", LudoColor.BLUE to "peer-b")
        assertEquals(LudoColor.BLUE, LudoPeerAuthorization.findRemoteColor(ids, names, "peer-b", "Alex", true))
        assertEquals(null, LudoPeerAuthorization.findRemoteColor(emptyMap(), names, "", "Alex", true))
    }

    @Test fun duplicateStablePeerIdsAreRejectedAsAmbiguous() {
        val names = mapOf(LudoColor.RED to "Alex", LudoColor.BLUE to "Alex")
        val ids = mapOf(LudoColor.RED to "peer-a", LudoColor.BLUE to " peer-a ")
        assertEquals(null, LudoPeerAuthorization.findRemoteColor(ids, names, "peer-a", "Alex", true))
    }

    @Test fun stablePeerIdLookupTrimsTransportWhitespace() {
        val names = mapOf(LudoColor.RED to "Alex", LudoColor.BLUE to "Alex")
        val ids = mapOf(LudoColor.RED to "peer-a", LudoColor.BLUE to "peer-b")
        assertEquals(LudoColor.BLUE, LudoPeerAuthorization.findRemoteColor(ids, names, " peer-b ", "Alex", false))
    }

    @Test fun legacyNameLookupRejectsAmbiguousDuplicateNames() {
        val names = mapOf(LudoColor.RED to "Alex", LudoColor.BLUE to "Alex")
        assertEquals(null, LudoPeerAuthorization.findRemoteColor(emptyMap(), names, "", "Alex", true))
    }
}


class LudoInviteAdmissionPolicyTest {
    @Test fun openRoomsKeepTheirExistingJoinBehaviour() {
        assertTrue(LudoInviteAdmissionPolicy.canAccept(null, "peer-a"))
        assertTrue(LudoInviteAdmissionPolicy.canAccept(null, ""))
    }

    @Test fun targetedRoomOnlyAdmitsTheInvitedStablePeer() {
        val invited = setOf("peer-a")
        assertTrue(LudoInviteAdmissionPolicy.canAccept(invited, " peer-a "))
        assertFalse(LudoInviteAdmissionPolicy.canAccept(invited, "peer-b"))
        assertFalse(LudoInviteAdmissionPolicy.canAccept(invited, ""))
    }

    @Test fun acceptedPeerIsRemovedButRoomRemainsRestricted() {
        val remaining = LudoInviteAdmissionPolicy.afterAccept(setOf("peer-a", "peer-b"), "peer-a")
        assertEquals(setOf("peer-b"), remaining)
        assertFalse(LudoInviteAdmissionPolicy.canAccept(remaining, "peer-a"))
        assertTrue(LudoInviteAdmissionPolicy.canAccept(remaining, "peer-b"))
    }

    @Test fun emptyRestrictedSetDoesNotBecomeAnOpenRoom() {
        val remaining = LudoInviteAdmissionPolicy.afterAccept(setOf("peer-a"), "peer-a")
        assertEquals(emptySet<String>(), remaining)
        assertFalse(LudoInviteAdmissionPolicy.canAccept(remaining, "peer-b"))
    }
}
