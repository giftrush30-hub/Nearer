package com.nearer.app

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

internal data class PendingOnlineVoiceNote(
    val id: String,
    val conversationId: String,
    val accountId: String,
    val durationSeconds: Int,
    val createdAtMillis: Long,
    val fileName: String
)

/**
 * Durable, local-only outbox for online voice notes.
 * A failed upload never destroys the user's recording; retries survive app restarts.
 */
internal class OnlineVoiceNoteQueue(context: Context) {
    private val appContext = context.applicationContext
    private val directory = File(appContext.filesDir, "nearer_online_voice_outbox").apply { mkdirs() }
    private val preferences = appContext.getSharedPreferences("nearer_online_voice_outbox", Context.MODE_PRIVATE)

    @Synchronized
    fun enqueue(uri: Uri, conversationId: String, durationSeconds: Int, accountId: String): PendingOnlineVoiceNote {
        require(conversationId.isNotBlank()) { "Choose an online conversation first." }
        require(accountId.isNotBlank()) { "Connect your online account before saving a voice note." }
        require(durationSeconds in 1..600) { "Voice note duration must be between 1 second and 10 minutes." }
        val id = UUID.randomUUID().toString()
        val fileName = "$id.m4a"
        val destination = safeFile(fileName)
        try {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Could not read the recorded voice note.")
            input.use { source -> destination.outputStream().buffered().use { output -> source.copyTo(output) } }
            require(destination.length() > 0L) { "The voice recording is empty." }
            require(GiftRushVoiceUploadPolicy.acceptsByteCount(destination.length())) {
                "Voice note must be 15 MB or smaller."
            }
            val item = PendingOnlineVoiceNote(id, conversationId, accountId, durationSeconds, System.currentTimeMillis(), fileName)
            val all = list().toMutableList().apply { add(item) }
            persist(all)
            return item
        } catch (error: Exception) {
            destination.delete()
            throw error
        }
    }

    @Synchronized
    fun list(): List<PendingOnlineVoiceNote> {
        val raw = preferences.getString(KEY_ITEMS, null) ?: return emptyList()
        val rows = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until rows.length()) {
                val row = rows.optJSONObject(index) ?: continue
                val item = PendingOnlineVoiceNote(
                    id = row.optString("id"),
                    conversationId = row.optString("conversationId"),
                    accountId = row.optString("accountId"),
                    durationSeconds = row.optInt("durationSeconds"),
                    createdAtMillis = row.optLong("createdAtMillis"),
                    fileName = row.optString("fileName")
                )
                if (item.id.isNotBlank() && item.conversationId.isNotBlank() && item.accountId.isNotBlank() &&
                    item.durationSeconds in 1..600 && item.fileName == "${item.id}.m4a" &&
                    runCatching { safeFile(item.fileName).isFile }.getOrDefault(false)
                ) add(item)
            }
        }
    }

    @Synchronized
    fun listForAccount(accountId: String): List<PendingOnlineVoiceNote> {
        require(accountId.isNotBlank()) { "A connected account is required." }
        return list().filter { it.accountId == accountId }
    }

    fun fileFor(item: PendingOnlineVoiceNote, accountId: String): File {
        require(accountId.isNotBlank() && item.accountId == accountId) { "This voice note belongs to a different online account." }
        require(item.fileName == "${item.id}.m4a") { "Invalid queued voice note." }
        return safeFile(item.fileName).also {
            require(it.isFile && it.length() > 0L) { "The saved voice recording could not be found." }
        }
    }

    @Synchronized
    fun remove(id: String): Boolean {
        val current = list()
        val removed = current.firstOrNull { it.id == id } ?: return true
        val file = safeFile(removed.fileName)
        val deleted = runCatching { !file.exists() || file.delete() }.getOrDefault(false)
        if (!deleted) return false
        val remaining = current.filterNot { it.id == id }
        // Delete bytes first: even if metadata persistence fails, list() will ignore
        // the stale row because its private audio file no longer exists. This avoids
        // offering a retry for a voice note that the server already accepted.
        return runCatching { persist(remaining); true }.getOrDefault(false)
    }

    private fun persist(items: List<PendingOnlineVoiceNote>) {
        val rows = JSONArray()
        items.forEach { item ->
            rows.put(
                JSONObject()
                    .put("id", item.id)
                    .put("conversationId", item.conversationId)
                    .put("accountId", item.accountId)
                    .put("durationSeconds", item.durationSeconds)
                    .put("createdAtMillis", item.createdAtMillis)
                    .put("fileName", item.fileName)
            )
        }
        check(preferences.edit().putString(KEY_ITEMS, rows.toString()).commit()) {
            "Could not save the voice note to NeaRer’s local outbox."
        }
    }

    private fun safeFile(name: String): File {
        require(name.matches(Regex("[0-9a-fA-F-]{36}\\.m4a"))) { "Invalid voice-note file name." }
        return File(directory, name).canonicalFile.also {
            require(it.parentFile == directory.canonicalFile) { "Invalid voice-note storage path." }
        }
    }

    private companion object { const val KEY_ITEMS = "pending_items_v1" }
}
