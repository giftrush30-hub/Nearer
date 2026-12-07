package com.nearer.app

/**
 * Pure local rules for Chats privacy features.
 *
 * These rules deliberately do not claim that an unknown peer is authenticated:
 * callers must pass the result of the existing Nearby identity verification.
 */
internal object ChatPrivacyPolicy {
    enum class Visibility { EVERYONE, CONTACTS, NOBODY }
    enum class ProfileField { PHOTO, ABOUT }

    data class ProfileVisibility(
        val photo: Visibility = Visibility.CONTACTS,
        val about: Visibility = Visibility.CONTACTS
    )

    enum class RequestState { PENDING, ACCEPTED, DECLINED, BLOCKED }

    data class ContactRequest(
        val peerId: String,
        val displayName: String,
        val createdAtMillis: Long,
        val state: RequestState = RequestState.PENDING
    )

    enum class ExpiryDuration(val millis: Long) {
        OFF(0L),
        AFTER_24_HOURS(24L * 60L * 60L * 1000L),
        AFTER_7_DAYS(7L * 24L * 60L * 60L * 1000L),
        AFTER_90_DAYS(90L * 24L * 60L * 60L * 1000L)
    }

    const val MAX_ABOUT_LENGTH = 120

    /** Keep a short, single-line profile description without control characters. */
    fun normalizeAbout(value: String?): String =
        value.orEmpty()
            .map { if (it.isWhitespace()) ' ' else it }
            .filterNot { Character.isISOControl(it) }
            .joinToString("")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_ABOUT_LENGTH)

    fun normalizePeerId(peerId: String?): String? {
        val value = peerId?.trim()?.uppercase(java.util.Locale.ROOT) ?: return null
        // Stable IDs are protocol identifiers, not display text. Reject invisible
        // control bytes as well as whitespace so malformed packet identities cannot
        // compare equal after normalization or leak into persisted request metadata.
        if (value.isBlank() || value.length > 128 ||
            value.any { it.isWhitespace() || Character.isISOControl(it) }) return null
        return value
    }

    /** A verified, non-blocked peer outside the trusted list belongs in requests, not the inbox. */
    fun shouldCreateContactRequest(
        peerId: String?,
        identityVerified: Boolean,
        trustedPeerIds: Set<String>,
        blockedPeerIds: Set<String>
    ): Boolean {
        val normalized = normalizePeerId(peerId) ?: return false
        if (!identityVerified) return false
        if (trustedPeerIds.any { normalizePeerId(it) == normalized }) return false
        if (blockedPeerIds.any { normalizePeerId(it) == normalized }) return false
        return true
    }

    fun transitionRequest(
        request: ContactRequest,
        next: RequestState
    ): ContactRequest? {
        if (normalizePeerId(request.peerId) == null || request.state != RequestState.PENDING) return null
        if (next == RequestState.PENDING) return null
        return request.copy(peerId = normalizePeerId(request.peerId)!!, state = next)
    }

    fun canViewProfileField(
        field: ProfileField,
        visibility: ProfileVisibility,
        ownerPeerId: String?,
        viewerPeerId: String?,
        trustedPeerIds: Set<String>
    ): Boolean {
        val owner = normalizePeerId(ownerPeerId) ?: return false
        val viewer = normalizePeerId(viewerPeerId) ?: return false
        if (owner == viewer) return true
        val rule = when (field) {
            ProfileField.PHOTO -> visibility.photo
            ProfileField.ABOUT -> visibility.about
        }
        return when (rule) {
            Visibility.EVERYONE -> true
            Visibility.CONTACTS -> trustedPeerIds.any { normalizePeerId(it) == viewer }
            Visibility.NOBODY -> false
        }
    }

    /**
     * Final gate for a future profile-share transport. Callers must provide the
     * authenticated stable identity and current block list; a visibility setting
     * must never override failed identity verification or a block.
     */
    fun canShareProfileField(
        field: ProfileField,
        visibility: ProfileVisibility,
        ownerPeerId: String?,
        viewerPeerId: String?,
        identityVerified: Boolean,
        trustedPeerIds: Set<String>,
        blockedPeerIds: Set<String>
    ): Boolean {
        if (!identityVerified) return false
        val viewer = normalizePeerId(viewerPeerId) ?: return false
        if (blockedPeerIds.any { normalizePeerId(it) == viewer }) return false
        return canViewProfileField(field, visibility, ownerPeerId, viewer, trustedPeerIds)
    }

    /**
     * Legacy messages without a sender expiry envelope use the recipient's local
     * default. New messages carry the sender's selected absolute expiry in the
     * authenticated encrypted payload, so both phones can remove their own copy.
     */
    fun expiresAtMillis(receivedAtMillis: Long, duration: ExpiryDuration): Long? {
        if (duration == ExpiryDuration.OFF || receivedAtMillis < 0L) return null
        return if (Long.MAX_VALUE - receivedAtMillis < duration.millis) Long.MAX_VALUE
        else receivedAtMillis + duration.millis
    }

    fun isExpired(receivedAtMillis: Long, duration: ExpiryDuration, nowMillis: Long): Boolean {
        val expiry = expiresAtMillis(receivedAtMillis, duration) ?: return false
        return nowMillis >= expiry
    }
}
