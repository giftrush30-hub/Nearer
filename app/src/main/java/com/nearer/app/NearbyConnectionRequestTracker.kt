package com.nearer.app

/**
 * Suppresses simultaneous manual connection requests to the same endpoint or
 * stable peer identity. The reservation is released when the request fails,
 * the handshake completes, the endpoint disconnects, or the request times out.
 * A discovery miss alone does not cancel an in-flight connection attempt.
 */
internal class NearbyConnectionRequestTracker {
    private val pendingByEndpoint = HashMap<String, String?>()
    private val pendingByPeer = HashMap<String, String>()
    private val acceptedEndpoints = HashSet<String>()

    @Synchronized
    fun begin(endpointId: String, advertisedPeerId: String?): Boolean {
        if (endpointId.isBlank() || pendingByEndpoint.containsKey(endpointId)) return false
        val peerId = NeaRerIdentity.normalize(advertisedPeerId)
        if (peerId != null && pendingByPeer.containsKey(peerId)) return false
        pendingByEndpoint[endpointId] = peerId
        if (peerId != null) pendingByPeer[peerId] = endpointId
        return true
    }

    @Synchronized
    fun isPending(endpointId: String): Boolean = endpointId in pendingByEndpoint

    @Synchronized
    fun markAccepted(endpointId: String) {
        if (endpointId in pendingByEndpoint) acceptedEndpoints.add(endpointId)
    }

    @Synchronized
    fun isAccepted(endpointId: String): Boolean = endpointId in acceptedEndpoints

    /** Expires only a request that has not yet reached the connection-result callback. */
    @Synchronized
    fun expire(endpointId: String): Boolean {
        if (endpointId !in pendingByEndpoint || endpointId in acceptedEndpoints) return false
        return finish(endpointId)
    }

    @Synchronized
    fun finish(endpointId: String): Boolean {
        if (!pendingByEndpoint.containsKey(endpointId)) return false
        val peerId = pendingByEndpoint.remove(endpointId)
        acceptedEndpoints.remove(endpointId)
        if (peerId != null) pendingByPeer.remove(peerId, endpointId)
        return true
    }

    @Synchronized
    fun clearAll() {
        pendingByEndpoint.clear()
        pendingByPeer.clear()
        acceptedEndpoints.clear()
    }
}
