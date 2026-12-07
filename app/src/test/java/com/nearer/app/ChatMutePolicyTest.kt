package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMutePolicyTest {
    @Test fun muteAndUnmuteUsesStableConversationId() {
        val muted = ChatMutePolicy.toggle(emptySet(), " group:123456 ")
        assertTrue(ChatMutePolicy.isMuted("GROUP:123456", muted))
        assertFalse(ChatMutePolicy.isMuted("GROUP:654321", muted))
        assertEquals(emptySet<String>(), ChatMutePolicy.toggle(muted, "group:123456"))
    }

    @Test fun invalidConversationIdsCannotBeMuted() {
        assertEquals(emptySet<String>(), ChatMutePolicy.toggle(emptySet(), null))
        assertEquals(emptySet<String>(), ChatMutePolicy.toggle(emptySet(), " "))
        assertEquals(emptySet<String>(), ChatMutePolicy.toggle(emptySet(), "bad id"))
        assertEquals(emptySet<String>(), ChatMutePolicy.toggle(emptySet(), "x".repeat(129)))
    }

    @Test fun mutedConversationDoesNotRaiseAnAlert() {
        val muted = setOf("PEER123")
        assertFalse(ChatMutePolicy.shouldNotify("peer123", muted))
        assertTrue(ChatMutePolicy.shouldNotify("peer456", muted))
    }
}
