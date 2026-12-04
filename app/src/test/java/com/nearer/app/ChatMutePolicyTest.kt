package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMutePolicyTest {
    @Test fun muteAndUnmuteUsesStablePeerId() {
        val muted = ChatMutePolicy.toggle(emptySet(), " abcd1234 ")
        assertTrue(ChatMutePolicy.isMuted("ABCD1234", muted))
        assertFalse(ChatMutePolicy.isMuted("OTHER123", muted))
        assertEquals(emptySet<String>(), ChatMutePolicy.toggle(muted, "abcd1234"))
    }

    @Test fun invalidPeerIdsCannotBeMuted() {
        assertEquals(emptySet<String>(), ChatMutePolicy.toggle(emptySet(), null))
        assertEquals(emptySet<String>(), ChatMutePolicy.toggle(emptySet(), "   "))
        assertEquals(emptySet<String>(), ChatMutePolicy.toggle(emptySet(), "x".repeat(129)))
        assertEquals(emptySet<String>(), ChatMutePolicy.toggle(emptySet(), "has space"))
    }

    @Test fun oldMixedCaseEntriesStillMatch() {
        assertTrue(ChatMutePolicy.isMuted("peer123", setOf("PEER123")))
    }

    @Test fun muteDecisionIsSpecificToTheConversation() {
        assertTrue(ChatMutePolicy.shouldNotify("PEER123", emptySet()))
        assertFalse(ChatMutePolicy.shouldNotify("peer123", setOf("PEER123")))
        assertTrue(ChatMutePolicy.shouldNotify("OTHER123", setOf("PEER123")))
        assertTrue(ChatMutePolicy.shouldNotify(null, setOf("PEER123")))
    }
}
