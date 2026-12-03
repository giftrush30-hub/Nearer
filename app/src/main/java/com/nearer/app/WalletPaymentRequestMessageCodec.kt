package com.nearer.app

import org.json.JSONObject

/**
 * Versioned, bounded message envelope for Wallet payment requests.
 *
 * The authenticated nearby transport supplies the sender identity. A decoded
 * request is accepted only when that identity matches the requester ID inside
 * the payload and, when addressed, the target matches this device's public ID.
 * This is a request for review, never a payment instruction or settlement event.
 */
internal object WalletPaymentRequestMessageCodec {
    private const val PREFIX = "NR_WALLET_REQUEST:"
    private const val VERSION = 1
    private const val MAX_ENVELOPE_LENGTH = 2_048

    fun encode(payload: WalletPaymentRequestSharePayload, nowEpochMillis: Long): String? {
        if (payload.expiresAtEpochMillis <= nowEpochMillis) return null
        return runCatching {
            val json = JSONObject()
                .put("version", VERSION)
                .put("kind", payload.kind)
                .put("requestId", payload.requestId)
                .put("requesterPublicId", NeaRerIdentity.normalize(payload.requesterPublicId))
                .put("targetPublicId", payload.targetPublicId?.let(NeaRerIdentity::normalize) ?: JSONObject.NULL)
                .put("amountMinorUnits", payload.amountMinorUnits ?: JSONObject.NULL)
                .put("currencyCode", payload.currencyCode)
                .put("currencyScale", payload.currencyScale)
                .put("note", payload.note)
                .put("expiresAtEpochMillis", payload.expiresAtEpochMillis)
                .put("isPaymentInstruction", false)
                .put("requiresRecipientReview", true)
                .put("requiresExplicitPayerAction", true)
            (PREFIX + json.toString()).takeIf { it.length <= MAX_ENVELOPE_LENGTH }
        }.getOrNull()
    }

    /**
     * [authenticatedSenderId] must come from the transport's authenticated
     * pairing identity, not from a display name or a field in this message.
     */
    fun decode(
        message: String,
        authenticatedSenderId: String,
        localPublicId: String,
        nowEpochMillis: Long
    ): WalletPaymentRequestSharePayload? {
        if (!message.startsWith(PREFIX) || message.length > MAX_ENVELOPE_LENGTH) return null
        val sender = NeaRerIdentity.normalize(authenticatedSenderId) ?: return null
        val localId = NeaRerIdentity.normalize(localPublicId) ?: return null
        return runCatching {
            val json = JSONObject(message.substring(PREFIX.length))
            if (json.optInt("version", -1) != VERSION) return null
            if (json.optString("kind") != "NEARER_PAYMENT_REQUEST") return null
            if (json.optBoolean("isPaymentInstruction", true)) return null
            if (!json.optBoolean("requiresRecipientReview", false)) return null
            if (!json.optBoolean("requiresExplicitPayerAction", false)) return null

            val requester = NeaRerIdentity.normalize(json.optString("requesterPublicId")) ?: return null
            if (requester != sender) return null
            val target = if (json.isNull("targetPublicId")) null
                else NeaRerIdentity.normalize(json.optString("targetPublicId")) ?: return null
            if (target != null && target != localId) return null

            val amount = if (json.isNull("amountMinorUnits")) null
                else json.getLong("amountMinorUnits")
            val expiresAt = json.getLong("expiresAtEpochMillis")
            if (expiresAt <= nowEpochMillis) return null

            WalletPaymentRequestSharePayload(
                requestId = json.getString("requestId"),
                requesterPublicId = requester,
                targetPublicId = target,
                amountMinorUnits = amount,
                currencyCode = json.getString("currencyCode"),
                currencyScale = json.getInt("currencyScale"),
                note = json.optString("note"),
                expiresAtEpochMillis = expiresAt
            )
        }.getOrNull()
    }
}
