package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatConversationSearchPolicyTest {
    private val messages = listOf(
        ChatMessage("1", "Meet by the library", false, "Received", conversationId = "p1"),
        ChatMessage("2", "I will be there", true, "Delivered", conversationId = "p1", replyToPreview = "Meet by the library"),
        ChatMessage("3", "Good morning", false, "Received", conversationId = "p1")
    )

    @Test fun searchFindsMessageTextWithoutCaseRules() {
        assertEquals(listOf("1"), ChatConversationSearchPolicy.filter(messages, "LIBRARY").map { it.id })
    }

    @Test fun searchAlsoFindsQuotedReplyText() {
        assertEquals(listOf("2"), ChatConversationSearchPolicy.filter(messages, "library").map { it.id }.filter { it == "2" })
    }

    @Test fun blankSearchKeepsOriginalOrderAndAllMessages() {
        assertEquals(messages, ChatConversationSearchPolicy.filter(messages, "  "))
    }

    @Test fun noMatchReturnsAnEmptyList() {
        assertEquals(emptyList<ChatMessage>(), ChatConversationSearchPolicy.filter(messages, "airport"))
    }
}
