package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UnifiedChatInboxPolicyTest {
    @Test fun apiMappingUsesRealLatestMessageAndUnreadCount() {
        val preview = UnifiedChatInboxPolicy.fromApiFields(
            conversationId = "gift-42",
            otherUserName = "Ada",
            groupTitle = null,
            lastMessage = "Are you nearby?",
            unreadCount = 3,
            lastMessageAt = "2026-12-12T08:00:00Z"
        )
        assertEquals("gift-42", preview?.conversationId)
        assertEquals("Ada", preview?.displayName)
        assertEquals("Are you nearby?", preview?.preview)
        assertEquals(3, preview?.unreadCount)
        assertEquals("2026-12-12T08:00:00Z", preview?.lastMessageAt)
    }

    @Test fun apiMappingSupportsGroupTitleAndSafeFallbacks() {
        val group = UnifiedChatInboxPolicy.fromApiFields("group-1", null, "Family", null, -2, null)
        assertEquals("Family", group?.displayName)
        assertEquals("Online conversation", group?.preview)
        assertEquals(0, group?.unreadCount)
        assertNull(UnifiedChatInboxPolicy.fromApiFields("", null, "No id", null, 0, null))
    }

    @Test fun filtersOnlineRowsByNameOrConversationId() {
        val rows = listOf(
            OnlineConversationPreview("gift-1", "Ada"),
            OnlineConversationPreview("gift-2", "Tunde"),
            OnlineConversationPreview("", "Invalid")
        )
        assertEquals(listOf("gift-1"), UnifiedChatInboxPolicy.filterOnline(rows, "ada").map { it.conversationId })
        assertEquals(listOf("gift-2"), UnifiedChatInboxPolicy.filterOnline(rows, "gift-2").map { it.conversationId })
    }

    @Test fun sortsByLatestMessageAndKeepsSeparatePeopleWithSameName() {
        val rows = listOf(
            OnlineConversationPreview("older", "Ada", "Hi", 0, "2026-12-10T10:00:00Z"),
            OnlineConversationPreview("newer", "Ada", "Hello", 2, "2026-12-11T10:00:00Z")
        )
        assertEquals(listOf("newer", "older"), UnifiedChatInboxPolicy.filterOnline(rows, "").map { it.conversationId })
    }
}
