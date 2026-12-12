package com.nearer.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/** A GiftRush-backed conversation shown alongside nearby conversations in one inbox. */
internal data class OnlineConversationPreview(
    val conversationId: String,
    val displayName: String,
    val preview: String = "Online conversation",
    val unreadCount: Int = 0,
    val lastMessageAt: String = ""
)

/**
 * Local private cache for remote inbox metadata. The access token is never persisted;
 * its SHA-256 digest only separates cached rows between signed-in accounts.
 */
internal object UnifiedChatInboxStore {
    private const val PREFS = "nearer_unified_chat_inbox"
    private const val MAX_ROWS = 100

    private fun accountKey(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }

    fun load(context: Context, token: String): List<OnlineConversationPreview> {
        if (token.isBlank()) return emptyList()
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(accountKey(token), null) ?: return emptyList()
        val rows = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until minOf(rows.length(), MAX_ROWS)).mapNotNull { index ->
            val row = rows.optJSONObject(index) ?: return@mapNotNull null
            val id = row.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = row.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            OnlineConversationPreview(
                id.take(160),
                name.take(64),
                row.optString("preview").take(160).ifBlank { "Online conversation" },
                row.optInt("unreadCount", 0).coerceAtLeast(0),
                row.optString("lastMessageAt").take(64)
            )
        }.distinctBy { it.conversationId }
    }

    fun save(context: Context, token: String, conversations: List<OnlineConversationPreview>) {
        if (token.isBlank()) return
        val rows = JSONArray()
        conversations.asSequence().take(MAX_ROWS).forEach { conversation ->
            if (conversation.conversationId.isNotBlank() && conversation.displayName.isNotBlank()) {
                rows.put(JSONObject()
                    .put("id", conversation.conversationId.take(160))
                    .put("name", conversation.displayName.take(64))
                    .put("preview", conversation.preview.take(160))
                    .put("unreadCount", conversation.unreadCount.coerceAtLeast(0))
                    .put("lastMessageAt", conversation.lastMessageAt.take(64)))
            }
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(accountKey(token), rows.toString())
            .apply()
    }
}

/**
 * Keeps route identity explicit. A GiftRush conversation ID is not a NeaRer peer ID,
 * so the inbox never guesses that two people are the same from matching display names.
 */
internal object UnifiedChatInboxPolicy {
    /**
     * Maps only conversation identity and display-name fields. giftTitle is
     * deliberately excluded because it is not a verified chat-message preview.
     */
    fun fromApiFields(
        conversationId: String,
        otherUserName: String?,
        groupTitle: String?
    ): OnlineConversationPreview? {
        val id = conversationId.trim().takeIf { it.isNotBlank() } ?: return null
        val name = otherUserName.orEmpty().trim()
            .ifBlank { groupTitle.orEmpty().trim() }
            .ifBlank { "Online conversation" }
        return OnlineConversationPreview(
            conversationId = id.take(160),
            displayName = name.take(64),
            preview = "Online conversation"
        )
    }

    fun fromApiFields(
        conversationId: String,
        otherUserName: String?,
        groupTitle: String?,
        lastMessage: String?,
        unreadCount: Int,
        lastMessageAt: String?
    ): OnlineConversationPreview? {
        val id = conversationId.trim()
        if (id.isBlank()) return null
        val name = groupTitle?.trim().takeUnless { it.isNullOrBlank() }
            ?: otherUserName?.trim().takeUnless { it.isNullOrBlank() }
            ?: "NeaRer member"
        val preview = lastMessage?.trim().takeUnless { it.isNullOrBlank() }
            ?: "Online conversation"
        return OnlineConversationPreview(
            id.take(160),
            name.take(64),
            preview.take(160),
            unreadCount.coerceAtLeast(0),
            lastMessageAt?.take(64).orEmpty()
        )
    }

    fun filterOnline(
        conversations: List<OnlineConversationPreview>,
        query: String
    ): List<OnlineConversationPreview> {
        val cleanQuery = query.trim()
        return conversations
            .filter { it.conversationId.isNotBlank() && it.displayName.isNotBlank() }
            .distinctBy { it.conversationId }
            .sortedWith(
                compareByDescending<OnlineConversationPreview> { it.lastMessageAt }
                    .thenByDescending { it.conversationId }
            )
            .filter {
                cleanQuery.isBlank() ||
                    it.displayName.contains(cleanQuery, ignoreCase = true) ||
                    it.conversationId.contains(cleanQuery, ignoreCase = true) ||
                    it.preview.contains(cleanQuery, ignoreCase = true)
            }
    }
}
