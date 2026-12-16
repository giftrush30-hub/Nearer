package com.nearer.app

/**
 * Session-scoped duplicate suppression for trusted-peer reconnect requests.
 * Temporary endpoint IDs are never treated as persistent identity. A short
 * stable-peer cooldown also prevents spoofed advertisements on fresh endpoints
 * from repeatedly triggering automatic connection attempts.
 */
internal class TrustedPeerReconnectTracker(
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS
) {
    private val pendingEndpoints = HashMap<String, Long>()
    private val pendingPeers = HashMap<String, Long>()

    @Synchronized
    fun shouldRequest(
        endpointId: String,
        stablePeerId: String,
        hasPinnedTrust: Boolean,
        alreadyConnected: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val peerId = NeaRerIdentity.normalize(stablePeerId) ?: return false
        if (endpointId.isBlank() || !hasPinnedTrust || alreadyConnected) return false
        pruneExpired(nowMillis)
        if (pendingEndpoints.containsKey(endpointId) || pendingPeers.containsKey(peerId)) return false
        pendingEndpoints[endpointId] = nowMillis
        pendingPeers[peerId] = nowMillis
        return true
    }

    /** Discovery loss clears only the temporary endpoint; peer cooldown remains. */
    @Synchronized
    fun clear(endpointId: String, authenticatedPeerId: String? = null) {
        if (endpointId.isNotBlank()) pendingEndpoints.remove(endpointId)
        // Only an authenticated connection/disconnection may clear the stable
        // identity cooldown. An unverified advertisement must not reset it.
        val peerId = NeaRerIdentity.normalize(authenticatedPeerId) ?: return
        pendingPeers.remove(peerId)
    }

    @Synchronized
    fun clearAll() {
        pendingEndpoints.clear()
        pendingPeers.clear()
    }

    private fun pruneExpired(nowMillis: Long) {
        pendingEndpoints.entries.removeAll { nowMillis - it.value >= cooldownMs }
        pendingPeers.entries.removeAll { nowMillis - it.value >= cooldownMs }
    }

    companion object {
        const val DEFAULT_COOLDOWN_MS = 30_000L
    }
}
