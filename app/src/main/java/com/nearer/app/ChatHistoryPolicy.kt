package com.nearer.app

/**
 * Keeps the on-device chat timeline bounded without casually evicting messages
 * waiting in the offline outbox. If the hard limit is reached entirely by
 * pending messages, the oldest pending item is the final eviction fallback.
 */
internal object ChatHistoryPolicy {
    const val MAX_MESSAGES = 500

    private val pendingDeliveryStates = setOf("Queued", "Interrupted", "Failed", "Sending…", "Sending...")

    fun trim(messages: MutableList<ChatMessage>, limit: Int = MAX_MESSAGES) {
        require(limit >= 0) { "Chat history limit cannot be negative" }
        while (messages.size > limit) {
            val evictIndex = messages.indexOfFirst { message ->
                !message.outgoing || message.delivery !in pendingDeliveryStates
            }.takeIf { it >= 0 } ?: 0
            messages.removeAt(evictIndex)
        }
    }
}
