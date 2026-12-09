package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class ChatProfileSyncPolicyTest {
    // Stable peer IDs follow BlockedPeerPolicy's 6- or 32-hex-character format.
    private val peerA = "ABCDEF"
    private val peerB = "BCDEFA"
    private val sample = ChatProfileSyncPolicy.Profile(peerA, "Ada", "Available", null, 1L)

    @Test fun acceptsOnlyAuthenticatedOwner() {
        val packet = ChatProfileSyncPolicy.encode(sample)!!
        assertNotNull(ChatProfileSyncPolicy.decode(packet, peerA, emptySet()))
        assertNull(ChatProfileSyncPolicy.decode(packet, peerB, emptySet()))
    }

    @Test fun acceptsFullLengthStablePeerId() {
        val fullId = "0123456789ABCDEF0123456789ABCDEF"
        val profile = ChatProfileSyncPolicy.Profile(fullId, "Ada", "Available", null, 1L)
        val packet = ChatProfileSyncPolicy.encode(profile)!!
        assertEquals(fullId, ChatProfileSyncPolicy.decode(packet, fullId, emptySet())?.ownerPeerId)
    }

    @Test fun rejectsBlockedAndMalformedPhoto() {
        val packet = ChatProfileSyncPolicy.encode(sample)!!
        assertNull(ChatProfileSyncPolicy.decode(packet, peerA, setOf(peerA)))
        val malformed = org.json.JSONObject(packet).put("photo", "not a photo!").toString()
        assertNull(ChatProfileSyncPolicy.decode(malformed, peerA, emptySet()))
    }

    @Test fun revisionsMustIncrease() {
        assertTrue(ChatProfileSyncPolicy.mayReplace(2L, 3L))
        assertFalse(ChatProfileSyncPolicy.mayReplace(3L, 3L))
        assertFalse(ChatProfileSyncPolicy.mayReplace(3L, 2L))
    }

    @Test fun photoIsSharedOnlyWithVerifiedTrustedUnblockedPeersByDefault() {
        val rules = ChatPrivacyPolicy.ProfileVisibility()
        assertTrue(ChatPrivacyPolicy.canShareProfileField(ChatPrivacyPolicy.ProfileField.PHOTO,
            rules, "OWNER", "FRIEND", true, setOf("FRIEND"), emptySet()))
        assertFalse(ChatPrivacyPolicy.canShareProfileField(ChatPrivacyPolicy.ProfileField.PHOTO,
            rules, "OWNER", "STRANGER", true, emptySet(), emptySet()))
        assertFalse(ChatPrivacyPolicy.canShareProfileField(ChatPrivacyPolicy.ProfileField.PHOTO,
            rules, "OWNER", "FRIEND", false, setOf("FRIEND"), emptySet()))
        assertFalse(ChatPrivacyPolicy.canShareProfileField(ChatPrivacyPolicy.ProfileField.PHOTO,
            rules, "OWNER", "FRIEND", true, setOf("FRIEND"), setOf("FRIEND")))
    }
}
