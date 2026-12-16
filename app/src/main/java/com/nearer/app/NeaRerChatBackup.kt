package com.nearer.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Portable chat-history backup. Only the documented "messages" value is exported;
 * account tokens, device keys, contact permissions, and other local preferences are excluded.
 */
internal object NeaRerChatBackup {
    private const val FORMAT = "nearer-chat-backup"
    private const val VERSION = 1
    private const val MAX_MESSAGES = 500
    private const val MAX_MESSAGE_BODY = 4_000

    data class RestoreResult(val restoredCount: Int, val totalCount: Int)

    fun create(context: Context, recoveryPassword: CharArray): ByteArray {
        val stored = ChatHistoryStorage.read(context)
        val source = if (stored.isNullOrBlank()) JSONArray() else JSONArray(stored)
        require(source.length() <= MAX_MESSAGES) { "Chat history is larger than the supported backup window." }
        val validated = validateMessages(source)
        val payload = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", System.currentTimeMillis())
            .put("messages", validated)
            .toString()
            .toByteArray(Charsets.UTF_8)
        val passwordCopy = recoveryPassword.copyOf()
        return try {
            EncryptedBackupArchive.encrypt(payload, passwordCopy)
        } finally {
            passwordCopy.fill('\u0000')
        }
    }

    /**
     * Fully decrypts and validates the imported snapshot before touching local storage.
     * Existing messages win on duplicate IDs; an invalid archive never overwrites history.
     */
    fun restore(
        context: Context,
        archive: ByteArray,
        recoveryPassword: CharArray
    ): RestoreResult {
        val passwordCopy = recoveryPassword.copyOf()
        val plaintext = try {
            EncryptedBackupArchive.decrypt(archive, passwordCopy)
        } finally {
            passwordCopy.fill('\u0000')
        }
        try {
            val root = JSONObject(plaintext.toString(Charsets.UTF_8))
            require(root.optString("format") == FORMAT) { "This file is not a NeaRer chat backup." }
            require(root.optInt("version", -1) == VERSION) { "This chat backup version is not supported." }
            val imported = validateMessages(root.getJSONArray("messages"))
            val preferences = context.applicationContext.getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
            val existingRaw = try {
                ChatHistoryStorage.read(context)
            } catch (_: Exception) {
                // A user-initiated restore is the recovery path for history that the
                // current Keystore key can no longer unlock. Preserve the old value
                // before replacing it; never silently discard the unreadable snapshot.
                val unreadable = preferences.getString("messages", null)
                if (!unreadable.isNullOrBlank() &&
                    preferences.getString("messages_recovery_backup", null).isNullOrBlank()
                ) {
                    val preserved = if (unreadable.startsWith("v1:")) {
                        unreadable
                    } else {
                        val legacyBytes = unreadable.toByteArray(Charsets.UTF_8)
                        try {
                            runCatching { ChatHistoryStorage.cipher.encrypt(context.applicationContext, legacyBytes) }
                                .getOrNull()
                                ?.takeIf { it.startsWith("v1:") }
                                ?: unreadable
                        } finally {
                            legacyBytes.fill(0)
                        }
                    }
                    check(preferences.edit().putString("messages_recovery_backup", preserved).commit()) {
                        "NeaRer could not preserve the existing unreadable history before restore."
                    }
                }
                null
            }
            val existing = if (existingRaw.isNullOrBlank()) JSONArray() else validateMessages(JSONArray(existingRaw))

            val byId = LinkedHashMap<String, JSONObject>()
            for (index in 0 until imported.length()) {
                val item = imported.getJSONObject(index)
                byId[item.getString("id")] = item
            }
            for (index in 0 until existing.length()) {
                val item = existing.getJSONObject(index)
                byId[item.getString("id")] = item // Current local state wins on conflict.
            }
            val merged = JSONArray()
            byId.values.toList().takeLast(MAX_MESSAGES).forEach(merged::put)
            check(ChatHistoryStorage.write(context, merged.toString())) {
                "NeaRer could not safely encrypt and save the restored chat history."
            }
            return RestoreResult(imported.length(), merged.length())
        } finally {
            plaintext.fill(0)
        }
    }

    private fun validateMessages(source: JSONArray): JSONArray {
        require(source.length() <= MAX_MESSAGES) { "This backup contains too many messages." }
        val ids = HashSet<String>()
        val output = JSONArray()
        for (index in 0 until source.length()) {
            val item = source.optJSONObject(index)
                ?: throw IllegalArgumentException("A chat message in this backup is invalid.")
            val id = item.optString("id")
            val body = item.optString("body")
            require(id.isNotBlank() && id.length <= 80 && ids.add(id)) {
                "This backup contains a missing or duplicate message ID."
            }
            require(body.isNotBlank() && body.length <= MAX_MESSAGE_BODY) {
                "This backup contains a message with invalid content."
            }
            require(item.has("outgoing")) { "This backup contains an incomplete chat message." }
            val timestamp = item.optLong("timestamp", -1L)
            require(timestamp >= 0L) { "This backup contains an invalid message date." }
            // Copy only the fields used by the app's existing chat-history reader.
            output.put(JSONObject()
                .put("id", id)
                .put("body", body)
                .put("outgoing", item.getBoolean("outgoing"))
                .put("delivery", item.optString("delivery", "Sent"))
                .put("timestamp", timestamp)
                .put("conversationId", item.optString("conversationId", ""))
                .put("conversationName", item.optString("conversationName", ""))
                .put("replyToMessageId", item.optString("replyToMessageId", ""))
                .put("replyToPreview", item.optString("replyToPreview", ""))
                .put("replyToSender", item.optString("replyToSender", ""))
                .put("editVersion", item.optInt("editVersion", 0).coerceIn(0, ChatEditPolicy.MAX_REVISION))
                .put("editedAt", item.optLong("editedAt", 0L).coerceAtLeast(0L))
                .put("readAt", item.optLong("readAt", 0L).coerceAtLeast(0L))
                .put("readReceiptSentAt", item.optLong("readReceiptSentAt", 0L).coerceAtLeast(0L))
                .put("deletedForEveryone", item.optBoolean("deletedForEveryone", false))
                .put("deletedAt", item.optLong("deletedAt", 0L).coerceAtLeast(0L))
                .put("reactions", item.optJSONObject("reactions") ?: JSONObject()))
        }
        return output
    }
}
