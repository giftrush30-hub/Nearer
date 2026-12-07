package com.nearer.app

/** Carries the sender's chosen expiry with the encrypted chat payload. */
internal data class DecodedChatExpiry(
    val body: String,
    val expiresAtMillis: Long?,
    val alreadyExpired: Boolean,
    val hasSenderPolicy: Boolean
)

internal object ChatExpiryEnvelope {
    private const val PREFIX = "NR_EXPIRY_V1:"
    private const val MAX_BODY_LENGTH = 3500
    private const val MAX_EXPIRY_HORIZON_MILLIS = 91L * 24L * 60L * 60L * 1000L

    fun encode(body: String, expiresAtMillis: Long?): String? {
        if (body.isBlank() || body.length > MAX_BODY_LENGTH) return null
        if (expiresAtMillis != null && expiresAtMillis <= 0L) return null
        return PREFIX + (expiresAtMillis ?: 0L) + ":" + body
    }

    fun decode(raw: String, nowMillis: Long): DecodedChatExpiry? {
        if (raw.isBlank() || raw.length > 3900) return null
        if (!raw.startsWith(PREFIX)) return DecodedChatExpiry(raw, null, false, false)
        val rest = raw.removePrefix(PREFIX)
        val separator = rest.indexOf(':')
        if (separator !in 1..16) return null
        val expiry = rest.substring(0, separator).toLongOrNull()?.takeIf { it >= 0L } ?: return null
        if (expiry > nowMillis && expiry - nowMillis > MAX_EXPIRY_HORIZON_MILLIS) return null
        val body = rest.substring(separator + 1)
        if (body.isBlank() || body.length > MAX_BODY_LENGTH) return null
        return DecodedChatExpiry(body, expiry.takeIf { it > 0L }, expiry > 0L && expiry <= nowMillis, true)
    }
}
