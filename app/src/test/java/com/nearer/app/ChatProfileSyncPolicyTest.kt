package com.nearer.app

import org.junit.Assert.*
import org.junit.Test

class ChatProfileSyncPolicyTest {
    private val sample = ChatProfileSyncPolicy.Profile("PEER_A", "Ada", "Available", null, 1L)
    @Test fun acceptsOnlyAuthenticatedOwner() {
        val packet = ChatProfileSyncPolicy.encode(sample)!!
        assertNotNull(ChatProfileSyncPolicy.decode(packet, "peer_a", emptySet()))
        assertNull(ChatProfileSyncPolicy.decode(packet, "peer_b", emptySet()))
    }
    @Test fun rejectsBlockedAndMalformedPhoto() {
        val packet = ChatProfileSyncPolicy.encode(sample)!!
        assertNull(ChatProfileSyncPolicy.decode(packet, "PEER_A", setOf("peer_a")))
        val malformed = packet.replace("\\"photo\\":null", "\\"photo\\":\\"not a photo!\\"")
        assertNull(ChatProfileSyncPolicy.decode(malformed, "PEER_A", emptySet()))
    }
    @Test fun revisionsMustIncrease() {
        assertTrue(ChatProfileSyncPolicy.mayReplace(2L, 3L))
        assertFalse(ChatProfileSyncPolicy.mayReplace(3L, 3L))
        assertFalse(ChatProfileSyncPolicy.mayReplace(3L, 2L))
    }
    @Test fun photoIsSharedOnlyWithVerifiedTrustedUnblockedPeersByDefault() {
        val rules = ChatPrivacyPolicy.ProfileVisibility()
        assertTrue(ChatPrivacyPolicy.canShareProfileField(ChatPrivacyPolicy.ProfileField.PHOTO, rules,
            "OWNER", "FRIEND", true, setOf("FRIEND"), emptySet()))
        assertFalse(ChatPrivacyPolicy.canShareProfileField(ChatPrivacyPolicy.ProfileField.PHOTO, rules,
            "OWNER", "STRANGER", true, emptySet(), emptySet()))
        assertFalse(ChatPrivacyPolicy.canShareProfileField(ChatPrivacyPolicy.ProfileField.PHOTO, rules,
            "OWNER", "FRIEND", false, setOf("FRIEND"), emptySet()))
        assertFalse(ChatPrivacyPolicy.canShareProfileField(ChatPrivacyPolicy.ProfileField.PHOTO, rules,
            "OWNER", "FRIEND", true, setOf("FRIEND"), setOf("FRIEND")))
    }
}
