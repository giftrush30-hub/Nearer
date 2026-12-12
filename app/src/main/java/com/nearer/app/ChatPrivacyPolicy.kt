package com.nearer.app

/**
 * Small, local-only rules for first-message requests.
 *
 * A request is permitted only after the transport has authenticated and pinned
 * both peer keys. A NeaRer ID by itself is not proof of identity.
 */
internal object ChatPrivacyPolicy {
    enum class RequestState { PENDING, ACCEPTED, DECLINED, BLOCKED }

    data class ContactRequest(
        val peerId: String,
        val displayName: String,
        val createdAtMillis: Long,
        val state: RequestState = RequestState.PENDING
    )

    fun shouldCreateContactRequest(
        peerId: String?,
        identityVerified: Boolean,
        trustedPeerIds: Set<String>,
        blockedPeerIds: Set<String>
    ): Boolean {
        val normalized = NeaRerIdentity.normalize(peerId) ?: return false
        if (!identityVerified) return false
        if (trustedPeerIds.any { NeaRerIdentity.normalize(it) == normalized }) return false
        if (blockedPeerIds.any { NeaRerIdentity.normalize(it) == normalized }) return false
        return true
    }

    fun transitionRequest(request: ContactRequest, next: RequestState): ContactRequest? {
        val peerId = NeaRerIdentity.normalize(request.peerId) ?: return null
        if (request.createdAtMillis < 0L || request.state != RequestState.PENDING) return null
        if (next == RequestState.PENDING) return null
        return request.copy(peerId = peerId, state = next)
    }

    /** Shared stable-identity normalization for group authorization rules. */
    fun normalizePeerId(value: String?): String? = NeaRerIdentity.normalize(value)

    fun normalizeDisplayName(value: String?): String =
        value.orEmpty()
            .filterNot { Character.isISOControl(it) }
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(48)
            .ifBlank { "NeaRer user" }
}
