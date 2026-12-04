package com.nearer.app

/** Stores mute choices by stable peer ID, never by temporary radio endpoint. */
internal object ChatMutePolicy {
    fun normalize(peerId: String?): String? {
        val value = peerId?.trim()?.uppercase(java.util.Locale.ROOT) ?: return null
        if (value.isBlank() || value.length > 128 || value.any { it.isWhitespace() }) return null
        return value
    }

    fun isMuted(peerId: String?, mutedPeerIds: Set<String>): Boolean {
        val normalized = normalize(peerId) ?: return false
        return mutedPeerIds.any { normalize(it) == normalized }
    }

    fun shouldNotify(peerId: String?, mutedPeerIds: Set<String>): Boolean =
        !isMuted(peerId, mutedPeerIds)

    fun toggle(mutedPeerIds: Set<String>, peerId: String?): Set<String> {
        val normalized = normalize(peerId) ?: return mutedPeerIds.toSet()
        val current = mutedPeerIds.mapNotNull(::normalize).toSet()
        return if (normalized in current) current - normalized else current + normalized
    }
}
