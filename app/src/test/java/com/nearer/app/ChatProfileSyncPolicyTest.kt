package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class ChatProfileSyncPolicyTest {
    private val profile = ChatProfileSyncPolicy.Profile("PEER_A", "Ada", "Available", null, 1L)

    @Test fun onlyAcceptsPayloadFromAuthenticatedOwner() {
        val raw = ChatProfileSyncPolicy.encode(profile)!!
        assertNotNull(ChatProfileSyncPolicy.decode(raw, "peer_a", emptySet()))
        assertNull(ChatProfileSyncPolicy.decode(raw, "peer_b", emptySet()))
    }

    @Test fun rejectsBlockedOwnersAndMalformedPhotos() {
        val raw = ChatProfileSyncPolicy.encode(profile)!!
        assertNull(ChatProfileSyncPolicy.decode(raw, "PEER_A", setOf("peer_a")))
        val malformed = raw.replace("\"photo\":null", "\"photo\":\"not a photo!\"")
        assertNull(ChatProfileSyncPolicy.decode(malformed, "PEER_A", emptySet()))
    }

    @Test fun visibilityRevocationIsExplicitInTheAuthenticatedProfilePacket() {
        val revoked = profile.copy(aboutVisible = false, photoVisible = false)
        val decoded = ChatProfileSyncPolicy.decode(ChatProfileSyncPolicy.encode(revoked)!!, "PEER_A", emptySet())!!
        assertFalse(decoded.aboutVisible)
        assertFalse(decoded.photoVisible)
    }

    @Test fun newerProfileRevisionWins() {
        assertTrue(ChatProfileSyncPolicy.mayReplace(2L, 3L))
        assertFalse(ChatProfileSyncPolicy.mayReplace(3L, 3L))
        assertFalse(ChatProfileSyncPolicy.mayReplace(3L, 2L))
    }
}
