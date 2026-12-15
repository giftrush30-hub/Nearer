package com.nearer.app

/**
 * File and voice-note routes are bound to the exact selected direct peer.
 * A saved peer that is not currently connected must never fall back to the
 * phone that happens to be connected to this device.
 */
internal object ChatDirectRoutePolicy {
    fun canUseConnectedDirectRoute(
        chatReady: Boolean,
        selectedPeerId: String?,
        connectedPeerId: String?,
        selectedPeerIsDirect: Boolean?
    ): Boolean {
        if (!chatReady || selectedPeerIsDirect == false) return false
        val connected = connectedPeerId?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val selected = selectedPeerId?.trim()?.takeIf { it.isNotEmpty() }
        return selected == null || selected == connected
    }
}
