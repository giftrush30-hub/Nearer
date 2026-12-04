package com.nearer.app

/**
 * Normalizes persistent nearby identities before privacy decisions.
 * Endpoint IDs are session-scoped and must never be persisted.
 */
internal object BlockedPeerPolicy {
    fun normalize(stableId: String?): String? {
        val value = stableId?.trim()?.uppercase(java.util.Locale.ROOT) ?: return null
        // Current IDs are 12-character NeaRer base32 IDs; retain support for
        // six-character legacy IDs and previously stored 32-character hex IDs.
        return NeaRerIdentity.normalize(value)
            ?: value.takeIf {
                it.length == 32 && it.all { character ->
                    character in '0'..'9' || character in 'A'..'F'
                }
            }
    }

    fun isBlocked(stableId: String?, blockedIds: Set<String>): Boolean {
        val normalized = normalize(stableId) ?: return false
        return blockedIds.any { normalize(it) == normalized }
    }

    fun add(stableId: String?, blockedIds: Set<String>): Set<String> {
        val normalized = normalize(stableId) ?: return blockedIds.mapNotNull(::normalize).toSet()
        return blockedIds.mapNotNull(::normalize).toSet() + normalized
    }

    fun remove(stableId: String?, blockedIds: Set<String>): Set<String> {
        val normalized = normalize(stableId) ?: return blockedIds.mapNotNull(::normalize).toSet()
        return blockedIds.mapNotNull(::normalize).toSet() - normalized
    }
}
