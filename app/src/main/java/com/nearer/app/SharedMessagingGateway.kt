package com.nearer.app

/**
 * Department-neutral messaging and authenticated-peer delivery API.
 *
 * Chats and Community own their message semantics and local persistence. This
 * gateway owns no policy or data; it delegates all delivery, encryption,
 * acknowledgement and durable retry behavior to the existing shared transport.
 */
internal interface SharedMessagingGateway {
    fun sendDirect(
        body: String,
        messageId: String = java.util.UUID.randomUUID().toString(),
        targetEndpointId: String? = null,
        replyQuote: ChatReplyPolicy.Quote? = null
    ): Boolean

    fun sendMesh(
        destinationPeerId: String,
        body: String,
        messageId: String = java.util.UUID.randomUUID().toString(),
        replyQuote: ChatReplyPolicy.Quote? = null
    ): Boolean

    fun sendToPeerIds(body: String, targetPeerIds: Set<String>): Boolean
    fun sendToNames(body: String, targetNames: Set<String>): Boolean
    fun sendDurableToPeerIds(body: String, targetPeerIds: Set<String>): Boolean

    fun sendDurableToPeerIdsWithReceipts(
        body: String,
        targetPeerIds: Set<String>,
        onReceiptMappingCommitted: ((Map<String, String>) -> Boolean)? = null
    ): Map<String, String>

    fun localIdentityId(): String
    fun stableIdentityForEndpoint(endpointId: String): String
    fun displayNameForEndpoint(endpointId: String): String
}

/** Thin adapter; all protocol, crypto, durable outbox and routing remain in the existing transport. */
internal class NearbySharedMessagingGateway(
    private val transport: NearbyConnectionsTransport
) : SharedMessagingGateway {
    override fun sendDirect(
        body: String,
        messageId: String,
        targetEndpointId: String?,
        replyQuote: ChatReplyPolicy.Quote?
    ): Boolean = transport.send(body, messageId, targetEndpointId, replyQuote)

    override fun sendMesh(
        destinationPeerId: String,
        body: String,
        messageId: String,
        replyQuote: ChatReplyPolicy.Quote?
    ): Boolean = transport.sendMeshMessage(destinationPeerId, body, messageId, replyQuote)

    override fun sendToPeerIds(body: String, targetPeerIds: Set<String>): Boolean =
        transport.sendToPeerIds(body, targetPeerIds)

    override fun sendToNames(body: String, targetNames: Set<String>): Boolean =
        transport.sendToNames(body, targetNames)

    override fun sendDurableToPeerIds(body: String, targetPeerIds: Set<String>): Boolean =
        transport.sendDurableToPeerIds(body, targetPeerIds)

    override fun sendDurableToPeerIdsWithReceipts(
        body: String,
        targetPeerIds: Set<String>,
        onReceiptMappingCommitted: ((Map<String, String>) -> Boolean)?
    ): Map<String, String> = transport.sendDurableToPeerIdsWithReceipts(
        body, targetPeerIds, onReceiptMappingCommitted
    )

    override fun localIdentityId(): String = transport.localIdentityId()
    override fun stableIdentityForEndpoint(endpointId: String): String =
        transport.stableIdentityForEndpoint(endpointId)
    override fun displayNameForEndpoint(endpointId: String): String =
        transport.displayNameForEndpoint(endpointId)
}
