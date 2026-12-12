package com.nearer.app

/** A GiftRush-backed conversation shown alongside nearby conversations in one inbox. */
internal data class OnlineConversationPreview(
    val conversationId: String,
    val displayName: String,
    val preview: String = "Online conversation"
)

/**
 * Keeps route identity explicit. A GiftRush conversation ID is not a NeaRer peer ID,
 * so the inbox never guesses that two people are the same from matching display names.
 */
internal object UnifiedChatInboxPolicy {
    fun filterOnline(
        conversations: List<OnlineConversationPreview>,
        query: String
    ): List<OnlineConversationPreview> {
        val cleanQuery = query.trim()
        return conversations
            .filter { it.conversationId.isNotBlank() && it.displayName.isNotBlank() }
            .distinctBy { it.conversationId }
            .filter {
                cleanQuery.isBlank() ||
                    it.displayName.contains(cleanQuery, ignoreCase = true) ||
                    it.conversationId.contains(cleanQuery, ignoreCase = true)
            }
    }
}
