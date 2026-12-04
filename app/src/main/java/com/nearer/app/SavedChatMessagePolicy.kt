package com.nearer.app

/** Keeps saved-message marks on this phone without changing the message itself. */
internal object SavedChatMessagePolicy {
    fun toggle(savedIds: Set<String>, messageId: String): Set<String> {
        val id = messageId.trim()
        if (id.isBlank() || id.length > 80) return savedIds.toSet()
        return if (id in savedIds) savedIds - id else savedIds + id
    }

    fun hasSavedMessage(conversationId: String, messages: List<ChatMessage>, savedIds: Set<String>): Boolean =
        conversationId.isNotBlank() && messages.any {
            it.conversationId == conversationId && it.id in savedIds
        }
}
