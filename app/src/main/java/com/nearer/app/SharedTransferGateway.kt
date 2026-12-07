package com.nearer.app

import android.net.Uri

/**
 * Department-neutral entry point for file payload delivery.
 *
 * Chats, Share and other departments may request transfers through this contract.
 * They must not own or instantiate NearbyConnectionsTransport, HyperTransfer
 * sessions, resume journals, or payload integrity logic.
 */
internal interface SharedTransferGateway {
    fun sendFile(endpointId: String, uri: Uri, displayName: String): Long?
    fun sendBundle(endpointId: String, bundleName: String, sources: List<NearbyBundleSource>): Boolean
    fun sendBundleToPeers(
        endpointIds: List<String>,
        bundleName: String,
        sources: List<NearbyBundleSource>
    ): Map<String, Boolean>
    fun pauseForPeer(endpointId: String): Boolean
    fun resumeForPeer(endpointId: String): Boolean
    fun pause(payloadId: Long): Boolean
    fun resume(payloadId: Long): Boolean
    fun cancel(payloadId: Long)
}

/**
 * Thin adapter over the one existing Nearby transfer implementation.
 * This intentionally contains no transfer state, protocol, storage or retry logic.
 */
internal class NearbySharedTransferGateway(
    private val transport: NearbyConnectionsTransport
) : SharedTransferGateway {
    override fun sendFile(endpointId: String, uri: Uri, displayName: String): Long? =
        transport.sendFile(endpointId, uri, displayName)

    override fun sendBundle(
        endpointId: String,
        bundleName: String,
        sources: List<NearbyBundleSource>
    ): Boolean = transport.sendBundle(endpointId, bundleName, sources)

    override fun sendBundleToPeers(
        endpointIds: List<String>,
        bundleName: String,
        sources: List<NearbyBundleSource>
    ): Map<String, Boolean> = transport.sendBundleToPeers(endpointIds, bundleName, sources)

    override fun pauseForPeer(endpointId: String): Boolean =
        transport.pauseOutgoingHyperTransferForPeer(endpointId)

    override fun resumeForPeer(endpointId: String): Boolean =
        transport.resumeOutgoingHyperTransferForPeer(endpointId)

    override fun pause(payloadId: Long): Boolean =
        transport.pauseOutgoingHyperTransfer(payloadId)

    override fun resume(payloadId: Long): Boolean =
        transport.resumeOutgoingHyperTransfer(payloadId)

    override fun cancel(payloadId: Long) {
        transport.cancelFile(payloadId)
    }
}
