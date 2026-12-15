package com.nearer.app

/**
 * Keeps request-based online chat refreshes predictable and inexpensive.
 *
 * Polling is only scheduled for a signed-in inbox or an open conversation.
 * The UI additionally gates the loop on the Activity being RESUMED.
 */
internal object OnlineChatPollingPolicy {
    const val OPEN_CONVERSATION_INTERVAL_MS = 10_000L
    const val INBOX_INTERVAL_MS = 30_000L
    const val MAX_RETRY_INTERVAL_MS = 120_000L

    fun intervalMillis(
        hasSession: Boolean,
        conversationId: String?,
        newChatOnly: Boolean,
        hasAccountIdentity: Boolean = true
    ): Long? {
        if (!hasSession) return null
        if (!conversationId.isNullOrBlank()) {
            if (!hasAccountIdentity) return null
            return OPEN_CONVERSATION_INTERVAL_MS
        }
        if (newChatOnly) return null
        return INBOX_INTERVAL_MS
    }

    /**
     * Back off failed refreshes so an unavailable connection does not trigger
     * repeated mobile-data requests. A successful request resets the caller's
     * failure counter and therefore returns to the normal interval.
     */
    fun nextDelayMillis(baseIntervalMillis: Long, consecutiveFailures: Int): Long {
        val base = baseIntervalMillis.coerceAtLeast(1L)
        if (consecutiveFailures <= 0) return base
        val multiplier = 1L shl consecutiveFailures.coerceIn(0, 20)
        if (base > MAX_RETRY_INTERVAL_MS / multiplier) return MAX_RETRY_INTERVAL_MS
        return (base * multiplier).coerceAtMost(MAX_RETRY_INTERVAL_MS)
    }
}
