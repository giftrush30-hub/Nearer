package com.nearer.app

/** Stores favourite conversation marks locally by stable conversation ID. */
internal object ChatFavouritePolicy {
    fun normalize(conversationId: String?): String? {
        val value = conversationId?.trim() ?: return null
        if (value.isBlank() || value.length > 128 || value.any(Char::isWhitespace)) return null
        return value
    }

    fun isFavourite(conversationId: String?, favouriteIds: Set<String>): Boolean {
        val normalized = normalize(conversationId) ?: return false
        return favouriteIds.any { normalize(it) == normalized }
    }

    fun toggle(favouriteIds: Set<String>, conversationId: String?): Set<String> {
        val normalized = normalize(conversationId) ?: return favouriteIds.mapNotNull(::normalize).toSet()
        val current = favouriteIds.mapNotNull(::normalize).toSet()
        return if (normalized in current) current - normalized else current + normalized
    }
}
