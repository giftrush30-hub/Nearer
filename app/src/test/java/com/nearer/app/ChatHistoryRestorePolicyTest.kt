package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ChatHistoryRestorePolicyTest {
    private fun message(id: String, body: String = id, timestamp: Long = 1L) =
        ChatMessage(id, body, false, "Received", timestamp)

    @Test fun restoredOrderIsKeptAndLiveMessagesAreAppended() {
        val merged = ChatHistoryRestorePolicy.merge(
            listOf(message("a"), message("b")),
            listOf(message("c"))
        )
        assertEquals(listOf("a", "b", "c"), merged.map { it.id })
    }

    @Test fun liveVersionWinsForAnExistingMessageId() {
        val merged = ChatHistoryRestorePolicy.merge(
            listOf(message("a", "saved"), message("b")),
            listOf(message("a", "updated", 2L))
        )
        assertEquals(listOf("a", "b"), merged.map { it.id })
        assertEquals("updated", merged.first().body)
        assertEquals(2L, merged.first().timestamp)
    }

    @Test fun duplicateIdsAreCollapsedWithoutChangingTheirOriginalPosition() {
        val merged = ChatHistoryRestorePolicy.merge(
            listOf(message("a", "old"), message("b"), message("a", "new")),
            emptyList()
        )
        assertEquals(listOf("a", "b"), merged.map { it.id })
        assertEquals("new", merged.first().body)
    }

    @Test fun mergedHistoryKeepsNewestEntriesWithinLimit() {
        val merged = ChatHistoryRestorePolicy.merge(
            (1..4).map { message(it.toString()) },
            listOf(message("5")),
            limit = 3
        )
        assertEquals(listOf("3", "4", "5"), merged.map { it.id })
    }

    @Test fun zeroLimitReturnsEmptyHistory() {
        assertEquals(emptyList<ChatMessage>(), ChatHistoryRestorePolicy.merge(
            listOf(message("a")), emptyList(), limit = 0
        ))
    }

    @Test fun negativeLimitIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            ChatHistoryRestorePolicy.merge(emptyList(), emptyList(), limit = -1)
        }
    }
}


class ChatHistorySnapshotReaderTest {
    @Test fun readsOnlyNewestWindowFromLargeSnapshot() {
        val snapshot = (1..1200).joinToString(prefix = "[", postfix = "]") {
            """{"id":"$it","body":"message-$it","outgoing":false}"""
        }
        val newest = ChatHistorySnapshotReader.readNewestObjects(snapshot, limit = 500)
        assertEquals(500, newest.size)
        assertEquals("701", newest.first().getString("id"))
        assertEquals("1200", newest.last().getString("id"))
    }

    @Test fun emptyArrayAndZeroLimitAreSupported() {
        assertEquals(0, ChatHistorySnapshotReader.readNewestObjects("[]").size)
        assertEquals(0, ChatHistorySnapshotReader.readNewestObjects("""[{"id":"1"}]""", limit = 0).size)
    }

    @Test fun malformedArraysAreRejected() {
        listOf(
            """{"id":"1"}""",
            """[{"id":"1"},]""",
            """[{"id":"1"}] trailing"""
        ).forEach { snapshot ->
            assertThrows(org.json.JSONException::class.java) {
                ChatHistorySnapshotReader.readNewestObjects(snapshot)
            }
        }
    }
}
