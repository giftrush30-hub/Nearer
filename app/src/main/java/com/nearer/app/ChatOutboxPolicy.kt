package com.nearer.app

/**
 * Selects locally queued one-to-one messages for retry after a secure route
 * becomes available. A retry is always pinned to the original stable peer ID.
 */
internal object ChatOutboxPolicy {
    fun pendingMessages(messages: List<ChatMessage>, peerId: String): List<ChatMessage> {
        val stablePeerId = NeaRerIdentity.normalize(peerId) ?: return emptyList()
        return messages.asSequence()
            .filter { message ->
                message.outgoing &&
                    NeaRerIdentity.normalize(message.conversationId) == stablePeerId &&
                    message.delivery in RETRYABLE_DELIVERY_STATES &&
                    message.body.isNotBlank() &&
                    !message.deletedForEveryone
            }
            .sortedBy { it.timestamp }
            .toList()
    }

    private val RETRYABLE_DELIVERY_STATES = setOf("Queued", "Interrupted", "Failed", "Sending…", "Sending...")
}
