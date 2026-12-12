package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatOutboxPolicyTest {
    private val peerA = "23456789ABCD"
    private val peerB = "3456789ABCDE"

    @Test fun retriesOnlyRetryableOutgoingMessagesForExactPeer() {
        val messages = listOf(
            ChatMessage("a1", "queued", true, "Queued", conversationId = peerA),
            ChatMessage("b1", "other peer", true, "Queued", conversationId = peerB),
            ChatMessage("a2", "interrupted", true, "Interrupted", conversationId = peerA),
            ChatMessage("a5", "legacy failure", true, "Failed", conversationId = peerA),
            ChatMessage("a3", "delivered", true, "Delivered", conversationId = peerA),
            ChatMessage("a4", "incoming", false, "Queued", conversationId = peerA),
            ChatMessage("a6", "already sending", true, "Sending…", conversationId = peerA)
        )

        assertEquals(listOf("a1", "a2", "a5", "a6"), ChatOutboxPolicy.pendingMessages(messages, peerA).map { it.id })
    }

    @Test fun retriesOldestFirstAndNeverRetriesDeletedOrBlankMessages() {
        val messages = listOf(
            ChatMessage("newer", "second", true, "Queued", timestamp = 20L, conversationId = peerA),
            ChatMessage("deleted", "deleted", true, "Queued", timestamp = 5L, conversationId = peerA, deletedForEveryone = true),
            ChatMessage("blank", "  ", true, "Queued", timestamp = 7L, conversationId = peerA),
            ChatMessage("older", "first", true, "Queued", timestamp = 10L, conversationId = peerA)
        )

        assertEquals(listOf("older", "newer"), ChatOutboxPolicy.pendingMessages(messages, peerA).map { it.id })
    }

    @Test fun normalizesStablePeerIdsWhenRestoredConversationUsesDifferentCase() {\n        val message = ChatMessage("legacy-case", "queued", true, "Queued", conversationId = peerA.lowercase())\n        assertEquals(listOf("legacy-case"), ChatOutboxPolicy.pendingMessages(listOf(message), peerA.lowercase()).map { it.id })\n    }\n\n    @Test fun invalidPeerDoesNotSelectAnyMessages() {
        assertTrue(ChatOutboxPolicy.pendingMessages(
            listOf(ChatMessage("a1", "queued", true, "Queued", conversationId = peerA)),
            "not-a-nearer-id"
        ).isEmpty())
    }
}
