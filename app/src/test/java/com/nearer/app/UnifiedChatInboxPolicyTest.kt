package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class UnifiedChatInboxPolicyTest {
    @Test fun apiMappingNeverUsesGiftTitleAsLatestMessagePreview() {
        val preview = UnifiedChatInboxPolicy.fromApiFields(
            conversationId = "gift-42",
            otherUserName = "Ada",
            groupTitle = null
        )
        assertEquals("gift-42", preview?.conversationId)
        assertEquals("Ada", preview?.displayName)
        assertEquals("Online conversation", preview?.preview)
    }

    @Test fun apiMappingSupportsGroupTitleAndRejectsMissingIds() {
        val group = UnifiedChatInboxPolicy.fromApiFields("group-1", null, "Family")
        assertEquals("Family", group?.displayName)
        assertEquals(null, UnifiedChatInboxPolicy.fromApiFields("", null, "No id"))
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
