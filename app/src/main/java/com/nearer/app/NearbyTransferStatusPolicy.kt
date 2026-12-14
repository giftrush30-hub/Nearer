package com.nearer.app

/**
 * Normalizes user-facing transfer status messages into lifecycle decisions.
 * HyperTransfer's success is emitted only after the authenticated recipient
 * returns a receipt matching the transfer ID, item ID and SHA-256 digest.
 */
internal object NearbyTransferStatusPolicy {
    fun isVerifiedOutgoingCompletion(message: String): Boolean =
        message.startsWith("File sent to the nearby phone and verified: ") ||
            message.startsWith("Verified and saved on the recipient's phone: ")

    /** Standard Nearby success confirms payload delivery, not the receiver's final library save. */
    fun isTransportOnlyOutgoingCompletion(message: String): Boolean =
        message.startsWith("File sent to the nearby phone: ") &&
            !isVerifiedOutgoingCompletion(message)

    fun outgoingCompletionFileName(message: String): String? {
        if (!isVerifiedOutgoingCompletion(message) && !isTransportOnlyOutgoingCompletion(message)) return null
        return message.substringAfter(":").trim().takeIf { it.isNotBlank() }
    }

    /** A stale success notice must never replace the status of a newer live transfer. */
    fun outgoingCompletionFileNameIfIdle(message: String, hasLiveTransfer: Boolean): String? =
        if (hasLiveTransfer) null else outgoingCompletionFileName(message)
}
