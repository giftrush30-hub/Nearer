package com.nearer.app

/** Guards the delete-for-everyone control event against forged authors and undelivered messages. */
internal object ChatDeletePolicy {
    fun canDeleteForEveryone(
        outgoing: Boolean,
        delivery: String,
        readAt: Long,
        alreadyDeleted: Boolean
    ): Boolean =
        outgoing && !alreadyDeleted && (delivery == "Delivered" || readAt > 0L)

    fun canApplyIncoming(
        outgoing: Boolean,
        conversationId: String,
        actorPeerId: String,
        alreadyDeleted: Boolean
    ): Boolean =
        !outgoing && !alreadyDeleted &&
            ChatPrivacyPolicy.normalizePeerId(conversationId) != null &&
            ChatPrivacyPolicy.normalizePeerId(actorPeerId) != null &&
            ChatPrivacyPolicy.normalizePeerId(conversationId) ==
                ChatPrivacyPolicy.normalizePeerId(actorPeerId)

    /** An idempotent retry may be acknowledged only for the original sender's copy. */
    fun canAcknowledgeIncoming(
        outgoing: Boolean,
        conversationId: String,
        actorPeerId: String
    ): Boolean =
        !outgoing &&
            ChatPrivacyPolicy.normalizePeerId(conversationId) != null &&
            ChatPrivacyPolicy.normalizePeerId(actorPeerId) != null &&
            ChatPrivacyPolicy.normalizePeerId(conversationId) ==
                ChatPrivacyPolicy.normalizePeerId(actorPeerId)

    fun isValidPacket(version: Int, messageId: String, deletedAt: Long): Boolean =
        version == 1 && isValidMessageId(messageId) && deletedAt > 0L

    fun isValidAcknowledgement(version: Int, messageId: String, acknowledgedAt: Long): Boolean =
        version == 1 && isValidMessageId(messageId) && acknowledgedAt > 0L

    private fun isValidMessageId(messageId: String): Boolean =
        messageId.isNotBlank() && messageId.length <= 80 &&
            messageId.none { Character.isISOControl(it) }
}
