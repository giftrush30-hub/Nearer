package com.nearer.app

import android.content.Context

/**
 * Local-only storage for inbox presentation choices.
 *
 * The Chats UI reads and writes through this small owner instead of carrying
 * SharedPreferences keys and migration details inside its composable.
 */
internal class ChatInboxPreferences(context: Context) {
    private val preferences = context.getSharedPreferences(STORE_NAME, Context.MODE_PRIVATE)

    fun pinnedIds(): Set<String> = readIds(KEY_PINNED, ChatFavouritePolicy::normalize)
    fun savePinnedIds(ids: Set<String>) = writeIds(KEY_PINNED, ids, ChatFavouritePolicy::normalize)

    fun archivedIds(): Set<String> = readIds(KEY_ARCHIVED, ChatFavouritePolicy::normalize)
    fun saveArchivedIds(ids: Set<String>) = writeIds(KEY_ARCHIVED, ids, ChatFavouritePolicy::normalize)

    fun favouriteIds(): Set<String> = readIds(KEY_FAVOURITES, ChatFavouritePolicy::normalize)
    fun saveFavouriteIds(ids: Set<String>) = writeIds(KEY_FAVOURITES, ids, ChatFavouritePolicy::normalize)

    fun mutedConversationIds(): Set<String> = readIds(KEY_MUTED, ChatMutePolicy::normalize)
    fun saveMutedConversationIds(ids: Set<String>) = writeIds(KEY_MUTED, ids, ChatMutePolicy::normalize)

    fun readThroughTimestamp(conversationId: String): Long =
        preferences.getLong("read_through_$conversationId", 0L)

    fun saveReadThroughTimestamp(conversationId: String, timestampMillis: Long) {
        preferences.edit().putLong("read_through_$conversationId", timestampMillis.coerceAtLeast(0L)).apply()
    }

    private fun readIds(key: String, normalize: (String?) -> String?): Set<String> =
        preferences.getStringSet(key, emptySet()).orEmpty().mapNotNull(normalize).toSet()

    private fun writeIds(
        key: String,
        ids: Set<String>,
        normalize: (String?) -> String?
    ) {
        preferences.edit().putStringSet(key, ids.mapNotNull(normalize).toMutableSet()).apply()
    }

    private companion object {
        const val STORE_NAME = "nearer_chat_inbox"
        const val KEY_PINNED = "pinned_conversations"
        const val KEY_ARCHIVED = "archived_conversations"
        const val KEY_FAVOURITES = "favourite_conversations"
        const val KEY_MUTED = "muted_conversations"
    }
}
