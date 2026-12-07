package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class ChatInboxPolicyTest {
    private fun message(id: String, peer: String, time: Long, body: String, name: String = peer) =
        ChatMessage(id, body, false, "Received", time, peer, name)

    private fun utc(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
        }.timeInMillis

    @Test fun timestampsUseTimeTodayYesterdayWeekdayAndShortDate() {
        val zone = TimeZone.getTimeZone("UTC")
        val now = utc(2026, 12, 7, 15)
        assertEquals("2:00 PM", ChatInboxPolicy.formatTimestamp(utc(2026, 12, 7, 14), now, Locale.US, zone))
        assertEquals("Yesterday", ChatInboxPolicy.formatTimestamp(utc(2026, 12, 6), now, Locale.US, zone))
        assertEquals("Fri", ChatInboxPolicy.formatTimestamp(utc(2026, 12, 4), now, Locale.US, zone))
        assertEquals("30/11/26", ChatInboxPolicy.formatTimestamp(utc(2026, 11, 30), now, Locale.US, zone))
    }

    @Test fun nigerianLocaleUses24HourTime() {
        val zone = TimeZone.getTimeZone("UTC")
        val now = utc(2026, 12, 7, 15)
        assertEquals("14:00", ChatInboxPolicy.formatTimestamp(utc(2026, 12, 7, 14), now, Locale("en", "NG"), zone))
    }

    private fun message(id: String, peer: String, time: Long, body: String, name: String = peer) =
        ChatMessage(id, body, false, "Received", time, peer, name)

    @Test fun searchFindsOlderMessagesNotOnlyLatestPreview() {
        val messages = listOf(
            message("old", "peer-a", 1, "Need the blue notebook"),
            message("new", "peer-a", 2, "Okay, see you")
        )
        assertEquals(listOf("peer-a"), ChatInboxPolicy.conversationIds(messages, emptyList(), "blue notebook"))
    }

    @Test fun pinnedConversationsSortBeforeNewerUnpinnedOnes() {
        val messages = listOf(
            message("new", "peer-new", 100, "Latest"),
            message("pin", "peer-pin", 10, "Important")
        )
        assertEquals(
            listOf("peer-pin", "peer-new"),
            ChatInboxPolicy.conversationIds(messages, emptyList(), pinnedIds = setOf("peer-pin"))
        )
    }

    @Test fun filtersDistinguishDirectMeshAndOfflineConversations() {
        val recipients = listOf(
            MeshRecipient("direct", "Direct", 0, true),
            MeshRecipient("mesh", "Mesh", 2, false)
        )
        val messages = listOf(
            message("a", "direct", 1, "one"),
            message("b", "mesh", 2, "two"),
            message("c", "offline", 3, "three")
        )
        assertEquals(listOf("direct"), ChatInboxPolicy.conversationIds(messages, recipients, filter = "Nearby"))
        assertEquals(listOf("mesh"), ChatInboxPolicy.conversationIds(messages, recipients, filter = "Via others"))
        assertEquals(listOf("offline"), ChatInboxPolicy.conversationIds(messages, recipients, filter = "Offline"))
    }

    @Test fun searchMatchesDisplayNameAndStableId() {
        val recipients = listOf(MeshRecipient("peer-123", "Ada", 0, true))
        assertEquals(listOf("peer-123"), ChatInboxPolicy.conversationIds(emptyList(), recipients, "ada"))
        assertEquals(listOf("peer-123"), ChatInboxPolicy.conversationIds(emptyList(), recipients, "123"))
    }
}
