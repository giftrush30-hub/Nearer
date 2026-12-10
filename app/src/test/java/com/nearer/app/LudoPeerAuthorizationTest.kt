package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject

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

class CommunityIngressPolicyTest {
    private val peerId = "23456789ABCD"

    private fun packet(action: String, token: Int, revision: Long = 1L): String =
        JSONObject().put("type", "ludo_action").put("matchId", "match-123")
            .put("action", action).put("token", token).put("revision", revision)
            .put("sender", "Player").toString()

    @Test fun acceptsOnlyWellFormedClassicLudoActions() {
        assertTrue(CommunityIngressPolicy.isValid(packet("roll", -1), peerId))
        assertTrue(CommunityIngressPolicy.isValid(packet("pass", -1), peerId))
        assertTrue(CommunityIngressPolicy.isValid(packet("move", 3), peerId))
    }

    @Test fun rejectsMismatchedActionAndTokenFields() {
        assertFalse(CommunityIngressPolicy.isValid(packet("roll", 0), peerId))
        assertFalse(CommunityIngressPolicy.isValid(packet("pass", 2), peerId))
        assertFalse(CommunityIngressPolicy.isValid(packet("move", -1), peerId))
        assertFalse(CommunityIngressPolicy.isValid(packet("move", 4), peerId))
        assertFalse(CommunityIngressPolicy.isValid(packet("teleport", 0), peerId))
    }

    @Test fun rejectsStaleOrUnauthenticatedActionEnvelopes() {
        assertFalse(CommunityIngressPolicy.isValid(packet("move", 1, -1L), peerId))
        assertFalse(CommunityIngressPolicy.isValid(packet("move", 1), ""))
        assertFalse(CommunityIngressPolicy.isValid(packet("move", 1), "NOT-A-NEARER-ID"))
    }
}
