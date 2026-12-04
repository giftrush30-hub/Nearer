package com.nearer.app

/** Finds messages in the open chat without changing or reordering saved history. */
internal object ChatConversationSearchPolicy {
    fun filter(messages: List<ChatMessage>, query: String): List<ChatMessage> {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return messages
        return messages.filter { message ->
            message.body.contains(cleanQuery, ignoreCase = true) ||
                message.replyToPreview.orEmpty().contains(cleanQuery, ignoreCase = true)
        }
    }
}
