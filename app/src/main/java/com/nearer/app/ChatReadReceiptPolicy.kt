package com.nearer.app

/** Authenticates and bounds direct-chat read receipts. */
internal object ChatReadReceiptPolicy {
    const val MAX_MESSAGE_IDS = 40
    private const val MAX_FUTURE_SKEW_MILLIS = 5 * 60_000L

    private fun isValidMessageId(value: String): Boolean =
        value.isNotBlank() && value.length <= 80 &&
            value.none { Character.isISOControl(it) }

    private fun samePeer(first: String?, second: String?): Boolean {
        val normalizedFirst = ChatPrivacyPolicy.normalizePeerId(first) ?: return false
        val normalizedSecond = ChatPrivacyPolicy.normalizePeerId(second) ?: return false
        return normalizedFirst == normalizedSecond
    }

    fun isValidPacket(version: Int, messageIds: List<String>, readAt: Long, now: Long): Boolean =
        version == 1 &&
            now >= 0L &&
            readAt > 0L &&
            (readAt <= now || readAt - now <= MAX_FUTURE_SKEW_MILLIS) &&
            messageIds.isNotEmpty() &&
            messageIds.size <= MAX_MESSAGE_IDS &&
            messageIds.all(::isValidMessageId) &&
            messageIds.distinct().size == messageIds.size

    fun shouldMarkRead(
        outgoing: Boolean,
        messageConversationId: String,
        selectedConversationId: String,
        readReceiptSentAt: Long,
        locallyReadAt: Long
    ): Boolean = !outgoing &&
        samePeer(messageConversationId, selectedConversationId) &&
        readReceiptSentAt <= 0L && locallyReadAt <= 0L

    fun shouldSendReceipt(
        outgoing: Boolean,
        messageConversationId: String,
        recipientPeerId: String,
        locallyReadAt: Long,
        readReceiptSentAt: Long
    ): Boolean = !outgoing &&
        samePeer(messageConversationId, recipientPeerId) &&
        locallyReadAt > 0L && readReceiptSentAt <= 0L

    fun canApplyReceipt(
        outgoing: Boolean,
        messageConversationId: String,
        actorPeerId: String,
        readAt: Long
    ): Boolean = outgoing &&
        samePeer(messageConversationId, actorPeerId) &&
        readAt > 0L
}
