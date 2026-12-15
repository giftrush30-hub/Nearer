package com.nearer.app

/**
 * Realtime Broadcast is the fast path for online delivery. These slower polls
 * reconcile canonical API history and recover missed events without wasting
 * mobile data when the socket is already connected.
 *
 * Polling only runs for a signed-in inbox or open conversation, and the UI
 * additionally gates it on the Activity being RESUMED.
 */
internal object OnlineChatPollingPolicy {
    const val OPEN_CONVERSATION_INTERVAL_MS = 10_000L
    const val INBOX_INTERVAL_MS = 30_000L
    const val MAX_RETRY_INTERVAL_MS = 120_000L

    fun intervalMillis(
        hasSession: Boolean,
        conversationId: String?,
        newChatOnly: Boolean
    ): Long? {
        if (!hasSession) return null
        if (!conversationId.isNullOrBlank()) return OPEN_CONVERSATION_INTERVAL_MS
        if (newChatOnly) return null
        return INBOX_INTERVAL_MS
    }

    /**
     * Back off failed reconciliation requests so an unavailable connection
     * cannot trigger repeated mobile-data requests. Success resets the caller's
     * failure counter and returns to the normal reconciliation interval.
     */
    fun nextDelayMillis(baseIntervalMillis: Long, consecutiveFailures: Int): Long {
        val base = baseIntervalMillis.coerceAtLeast(1L)
        if (consecutiveFailures <= 0) return base
        val multiplier = 1L shl consecutiveFailures.coerceIn(0, 20)
        if (base > MAX_RETRY_INTERVAL_MS / multiplier) return MAX_RETRY_INTERVAL_MS
        return (base * multiplier).coerceAtMost(MAX_RETRY_INTERVAL_MS)
    }
}
