package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedChatMessagePolicyTest {
    @Test fun savesAndRemovesMessageMarks() {
        val saved = SavedChatMessagePolicy.toggle(emptySet(), "message-1")
        assertEquals(setOf("message-1"), saved)
        assertEquals(emptySet<String>(), SavedChatMessagePolicy.toggle(saved, "message-1"))
    }

    @Test fun rejectsBlankOrOverlongMessageIds() {
        assertEquals(emptySet<String>(), SavedChatMessagePolicy.toggle(emptySet(), " "))
        assertEquals(emptySet<String>(), SavedChatMessagePolicy.toggle(emptySet(), "x".repeat(81)))
    }

    @Test fun findsSavedMessagesOnlyInTheirOwnChat() {
        val messages = listOf(
            ChatMessage("m1", "Hello", false, "Received", conversationId = "p1"),
            ChatMessage("m2", "Hi", true, "Delivered", conversationId = "p2")
        )
        assertTrue(SavedChatMessagePolicy.hasSavedMessage("p1", messages, setOf("m1")))
        assertFalse(SavedChatMessagePolicy.hasSavedMessage("p2", messages, setOf("m1")))
    }
}
