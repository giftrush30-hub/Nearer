package com.nearer.app

/**
 * Normalizes persistent nearby identities before privacy decisions.
 * Endpoint IDs are session-scoped and must never be persisted.
 *
 * Keep this aligned with NeaRerIdentity: current 12-character IDs and the
 * original six-character hexadecimal IDs are valid; arbitrary hashes are not.
 */
internal object BlockedPeerPolicy {
    fun normalize(stableId: String?): String? = NeaRerIdentity.normalize(stableId)

    fun isBlocked(stableId: String?, blockedIds: Set<String>): Boolean {
        val normalized = normalize(stableId) ?: return false
        return blockedIds.any { normalize(it) == normalized }
    }

    fun add(stableId: String?, blockedIds: Set<String>): Set<String> {
        val normalized = normalize(stableId) ?: return blockedIds.mapNotNull(::normalize).toSet()
        return blockedIds.mapNotNull(::normalize).toSet() + normalized
    }
}
