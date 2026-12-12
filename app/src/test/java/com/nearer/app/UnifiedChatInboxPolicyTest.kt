package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class UnifiedChatInboxPolicyTest {
    @Test fun apiMappingNeverUsesGiftTitleAsLatestMessagePreview() {
        val row = org.json.JSONObject()
            .put("id", "gift-42")
            .put("otherUserName", "Ada")
            .put("giftTitle", "Handmade shoes")
        val preview = UnifiedChatInboxPolicy.fromApiRow(row)
        assertEquals("gift-42", preview?.conversationId)
        assertEquals("Ada", preview?.displayName)
        assertEquals("Online conversation", preview?.preview)
    }

    @Test fun apiMappingSupportsGroupTitleAndRejectsMissingIds() {
        val group = org.json.JSONObject().put("id", "group-1").put("groupTitle", "Family")
        assertEquals("Family", UnifiedChatInboxPolicy.fromApiRow(group)?.displayName)
        assertEquals(null, UnifiedChatInboxPolicy.fromApiRow(org.json.JSONObject().put("groupTitle", "No id")))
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

    @Test fun removesDuplicateRemoteConversationIdsWithoutGuessingByName() {
        val rows = listOf(
            OnlineConversationPreview("gift-1", "Ada"),
            OnlineConversationPreview("gift-1", "Ada duplicate"),
            OnlineConversationPreview("gift-2", "Ada")
        )
        assertEquals(
            listOf("gift-1", "gift-2"),
            UnifiedChatInboxPolicy.filterOnline(rows, "").map { it.conversationId }
        )
    }
}
