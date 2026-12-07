package com.nearer.app

/** Stores mute choices by stable conversation ID, never by temporary radio endpoint. */
internal object ChatMutePolicy {
    fun normalize(conversationId: String?): String? {
        val value = conversationId?.trim()?.uppercase(java.util.Locale.ROOT) ?: return null
        if (value.isBlank() || value.length > 128 || value.any { it.isWhitespace() }) return null
        return value
    }

    fun isMuted(conversationId: String?, mutedConversationIds: Set<String>): Boolean {
        val normalized = normalize(conversationId) ?: return false
        return mutedConversationIds.any { normalize(it) == normalized }
    }

    fun shouldNotify(conversationId: String?, mutedConversationIds: Set<String>): Boolean =
        !isMuted(conversationId, mutedConversationIds)

    fun toggle(mutedConversationIds: Set<String>, conversationId: String?): Set<String> {
        val normalized = normalize(conversationId) ?: return mutedConversationIds.mapNotNull(::normalize).toSet()
        val current = mutedConversationIds.mapNotNull(::normalize).toSet()
        return if (normalized in current) current - normalized else current + normalized
    }
}
