package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class ChatProfileSyncPolicyTest {
    private val peerA = "ABCDEF234567"
    private val peerB = "BCDEFG345678"
    private val sample = ChatProfileSyncPolicy.Profile(peerA, "Ada", "Available", null, 1L)

    @Test fun acceptsOnlyAuthenticatedOwner() {
        val packet = ChatProfileSyncPolicy.encode(sample)!!
        assertNotNull(ChatProfileSyncPolicy.decode(packet, peerA, emptySet()))
        assertNull(ChatProfileSyncPolicy.decode(packet, peerB, emptySet()))
    }

    @Test fun rejectsBlockedAndMalformedPhoto() {
        val packet = ChatProfileSyncPolicy.encode(sample)!!
        assertNull(ChatProfileSyncPolicy.decode(packet, peerA, setOf(peerA)))
        val malformed = packet.replace("\\\"photo\\\":null", "\\\"photo\\\":\\\"not a photo!\\\"")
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
