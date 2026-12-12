package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ChatHistoryPolicyTest {
    private fun message(id: Int) =
        ChatMessage(id.toString(), "Message $id", false, "Received", id.toLong())

    @Test fun trimsOldestMessagesAndKeepsNewest() {
        val messages = (1..505).map(::message).toMutableList()
        ChatHistoryPolicy.trim(messages)
        assertEquals(ChatHistoryPolicy.MAX_MESSAGES, messages.size)
        assertEquals("6", messages.first().id)
        assertEquals("505", messages.last().id)
    }

    @Test fun leavesHistoryUnchangedWhenWithinLimit() {
        val messages = (1..3).map(::message).toMutableList()
        ChatHistoryPolicy.trim(messages)
        assertEquals(listOf("1", "2", "3"), messages.map { it.id })
    }

    @Test fun zeroLimitClearsHistory() {
        val messages = (1..3).map(::message).toMutableList()
        ChatHistoryPolicy.trim(messages, 0)
        assertEquals(0, messages.size)
    }

    @Test fun pendingOfflineMessagesArePreservedBeforeOlderHistory() {
        val messages = (1..501).map(::message).toMutableList()
        messages.add(ChatMessage("queued", "Waiting for contact", true, "Queued", timestamp = 0L, conversationId = "23456789ABCD"))

        ChatHistoryPolicy.trim(messages)

        assertEquals(ChatHistoryPolicy.MAX_MESSAGES, messages.size)
        assertEquals(1, messages.count { it.id == "queued" })
        assertEquals("2", messages.first().id)
    }

    @Test fun hardLimitStillAppliesWhenEveryMessageIsPending() {
        val messages = (1..3).map { id ->
            ChatMessage(id.toString(), "Queued $id", true, "Queued", id.toLong(), conversationId = "23456789ABCD")
        }.toMutableList()

        ChatHistoryPolicy.trim(messages, 2)

        assertEquals(listOf("2", "3"), messages.map { it.id })
    }

    @Test fun rejectsNegativeLimit() {
        assertThrows(IllegalArgumentException::class.java) {
            ChatHistoryPolicy.trim(mutableListOf(message(1)), -1)
        }
    }
}
