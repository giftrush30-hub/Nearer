package com.nearer.app

/**
 * Stable identity for a conversation, independent of the transport currently used.
 *
 * Nearby peer IDs and online conversation IDs are different namespaces. They must
 * never be compared as raw strings or joined using display names.
 */
internal sealed class ChatThreadIdentity {
    data class NearbyPeer(val stablePeerId: String) : ChatThreadIdentity()
    data class OnlineConversation(val conversationId: String) : ChatThreadIdentity()
    data class OnlineGroup(val conversationId: String) : ChatThreadIdentity()
}

/**
 * A verified cross-transport link supplied by an authenticated identity mapping.
 *
 * This is deliberately not constructible from a display name, phone contact match,
 * or an unverified online conversation preview.
 */
internal data class VerifiedChatIdentityLink(
    val stablePeerId: String,
    val onlineConversationId: String
)

/** Canonical keys and safe cross-transport matching for the unified Chats timeline. */
internal object UnifiedChatThreadIdentityPolicy {
    private const val MAX_ID_LENGTH = 160

    fun nearbyKey(stablePeerId: String?): String? =
        normalize(stablePeerId)?.let { "peer:$it" }

    fun onlineKey(conversationId: String?, isGroup: Boolean): String? =
        normalize(conversationId)?.let { if (isGroup) "online-group:$it" else "online:$it" }

    /**
     * Returns a shared peer key only when the online conversation is explicitly
     * linked to the same verified NeaRer stable peer identity.
     */
    fun canonicalKey(
        identity: ChatThreadIdentity,
        verifiedLinks: Collection<VerifiedChatIdentityLink>
    ): String? = when (identity) {
        is ChatThreadIdentity.NearbyPeer -> nearbyKey(identity.stablePeerId)
        is ChatThreadIdentity.OnlineConversation -> {
            val conversationId = normalize(identity.conversationId) ?: return null
            val link = verifiedLinks.singleOrNull {
                normalize(it.onlineConversationId) == conversationId &&
                    normalize(it.stablePeerId) != null
            }
            link?.let { nearbyKey(it.stablePeerId) } ?: "online:$conversationId"
        }
        is ChatThreadIdentity.OnlineGroup ->
            normalize(identity.conversationId)?.let { "online-group:$it" }
    }

    /** A malformed or ambiguous link must never join two people's histories. */
    fun validLinks(links: Collection<VerifiedChatIdentityLink>): List<VerifiedChatIdentityLink> {
        val normalized = links.mapNotNull { link ->
            val peer = normalize(link.stablePeerId) ?: return@mapNotNull null
            val conversation = normalize(link.onlineConversationId) ?: return@mapNotNull null
            VerifiedChatIdentityLink(peer, conversation)
        }
        val duplicateConversationIds = normalized.groupBy { it.onlineConversationId }
            .filterValues { it.map(VerifiedChatIdentityLink::stablePeerId).distinct().size > 1 }
            .keys
        val duplicatePeerIds = normalized.groupBy { it.stablePeerId }
            .filterValues { it.map(VerifiedChatIdentityLink::onlineConversationId).distinct().size > 1 }
            .keys
        return normalized.distinct().filterNot {
            it.onlineConversationId in duplicateConversationIds || it.stablePeerId in duplicatePeerIds
        }
    }

    private fun normalize(value: String?): String? =
        value?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_ID_LENGTH }
}
