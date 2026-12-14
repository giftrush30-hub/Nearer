package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class ChatProfileSyncPolicyTest {
    private val profile = ChatProfileSyncPolicy.Profile(
        ownerPeerId = "PEER_A",
        displayName = "Ada",
        about = "Available",
        photoBase64 = "AQID",
        revision = 1L
    )

    @Test fun acceptsOnlyTheAuthenticatedProfileOwner() {
        val raw = ChatProfileSyncPolicy.encode(profile)!!
        assertNotNull(ChatProfileSyncPolicy.decode(raw, "peer_a", emptySet()))
        assertNull(ChatProfileSyncPolicy.decode(raw, "peer_b", emptySet()))
    }

    @Test fun rejectsBlockedPeersAndMalformedPhotos() {
        val raw = ChatProfileSyncPolicy.encode(profile)!!
        assertNull(ChatProfileSyncPolicy.decode(raw, "PEER_A", setOf("peer_a")))
        val malformed = raw.replace("\"photo\":\"AQID\"", "\"photo\":\"not an image!\"")
        assertNull(ChatProfileSyncPolicy.decode(malformed, "PEER_A", emptySet()))
    }

    @Test fun hiddenPhotoAndAboutAreNotIncludedInEncodedPayload() {
        val raw = ChatProfileSyncPolicy.encode(
            profile.copy(aboutVisible = false, photoVisible = false)
        )!!
        val decoded = ChatProfileSyncPolicy.decode(raw, "PEER_A", emptySet())!!
        assertFalse(decoded.aboutVisible)
        assertFalse(decoded.photoVisible)
        assertNull(decoded.about)
        assertNull(decoded.photoBase64)
    }

    @Test fun rejectsPayloadThatClaimsHiddenFieldsAreVisible() {
        val raw = ChatProfileSyncPolicy.encode(profile.copy(photoVisible = false))!!
        val forged = raw.replace("\"photo\":null", "\"photo\":\"AQID\"")
        assertNull(ChatProfileSyncPolicy.decode(forged, "PEER_A", emptySet()))
    }

    @Test fun newerRevisionWinsAndOldOrDuplicateRevisionDoesNot() {
        assertTrue(ChatProfileSyncPolicy.mayReplace(2L, 3L))
        assertFalse(ChatProfileSyncPolicy.mayReplace(3L, 3L))
        assertFalse(ChatProfileSyncPolicy.mayReplace(3L, 2L))
        assertFalse(ChatProfileSyncPolicy.mayReplace(0L, 0L))
    }

    @Test fun rejectsOversizedAndInvalidPackets() {
        assertNull(ChatProfileSyncPolicy.decode("x".repeat(4_000), "PEER_A", emptySet()))
        assertNull(ChatProfileSyncPolicy.decode("{", "PEER_A", emptySet()))
        assertNull(ChatProfileSyncPolicy.encode(profile.copy(revision = 0L)))
    }
}
