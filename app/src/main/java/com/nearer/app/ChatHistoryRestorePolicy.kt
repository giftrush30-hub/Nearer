package com.nearer.app

/**
 * Reconciles the persisted chat snapshot with messages that became live while
 * restoration was in progress. Restored order is retained; live entries win
 * for matching IDs and newly-arrived live messages are appended.
 */
internal object ChatHistoryRestorePolicy {
    fun merge(
        restored: List<ChatMessage>,
        live: List<ChatMessage>,
        limit: Int = ChatHistoryPolicy.MAX_MESSAGES
    ): List<ChatMessage> {
        require(limit >= 0) { "Chat history limit cannot be negative" }
        val byId = LinkedHashMap<String, ChatMessage>()
        restored.forEach { message -> byId[message.id] = message }
        live.forEach { message -> byId[message.id] = message }
        return byId.values.toList().takeLast(limit)
    }
}
