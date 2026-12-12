package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatOutboxPolicyTest {
    private val peerA = "nr_aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
    private val peerB = "nr_bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"

    @Test fun retriesOnlyQueuedOrInterruptedOutgoingMessagesForExactPeer() {
        val messages = listOf(
            ChatMessage("a1", "queued", true, "Queued", conversationId = peerA),
            ChatMessage("b1", "other peer", true, "Queued", conversationId = peerB),
            ChatMessage("a2", "interrupted", true, "Interrupted", conversationId = peerA),
            ChatMessage("a3", "delivered", true, "Delivered", conversationId = peerA),
            ChatMessage("a4", "incoming", false, "Queued", conversationId = peerA)
        )

        assertEquals(listOf("a1", "a2"), ChatOutboxPolicy.pendingMessages(messages, peerA).map { it.id })
    }

    @Test fun retriesOldestFirstAndNeverRetriesDeletedMessages() {
        val messages = listOf(
            ChatMessage("newer", "second", true, "Queued", timestamp = 20L, conversationId = peerA),
            ChatMessage("deleted", "deleted", true, "Queued", timestamp = 5L, conversationId = peerA, deletedForEveryone = true),
            ChatMessage("older", "first", true, "Queued", timestamp = 10L, conversationId = peerA)
        )

        assertEquals(listOf("older", "newer"), ChatOutboxPolicy.pendingMessages(messages, peerA).map { it.id })
    }

    @Test fun invalidPeerDoesNotSelectAnyMessages() {
        assertTrue(ChatOutboxPolicy.pendingMessages(
            listOf(ChatMessage("a1", "queued", true, "Queued", conversationId = peerA)),
            "not-a-nearer-id"
        ).isEmpty())
    }
}
