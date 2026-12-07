package com.nearer.app

import org.json.JSONArray
import org.json.JSONObject

internal data class SentMediaEntry(
    val id: String,
    val uri: String,
    val displayName: String,
    val mimeType: String?,
    val sizeBytes: Long,
    val timestamp: Long,
    val conversationId: String?
)

internal object SentMediaCatalogPolicy {
    const val MAX_ENTRIES = 200
    private const val MAX_JSON_LENGTH = 256 * 1024

    fun create(
        id: String, uri: String, displayName: String, mimeType: String?,
        sizeBytes: Long, timestamp: Long, conversationId: String?
    ): SentMediaEntry? {
        if (id.isBlank() || id.length > 80 || id.any { Character.isISOControl(it) }) return null
        val parsed = runCatching { java.net.URI(uri) }.getOrNull() ?: return null
        if (parsed.scheme !in setOf("content", "file") || parsed.isOpaque && parsed.scheme != "content") return null
        if (uri.length > 2_048 || displayName.isBlank() || displayName.length > 140 ||
            displayName.any { Character.isISOControl(it) } || sizeBytes < 0L || timestamp <= 0L) return null
        val safeMime = mimeType?.takeIf { it.length <= 120 && !it.contains('\n') && !it.contains('\r') }
        val safeConversation = conversationId?.takeIf {
            it.isNotBlank() && it.length <= 128 && it.none { ch -> Character.isISOControl(ch) }
        }
        return SentMediaEntry(id, uri, displayName, safeMime, sizeBytes, timestamp, safeConversation)
    }

    fun encode(entries: List<SentMediaEntry>): String {
        val unique = LinkedHashMap<String, SentMediaEntry>()
        entries.forEach { entry ->
            create(entry.id, entry.uri, entry.displayName, entry.mimeType, entry.sizeBytes, entry.timestamp, entry.conversationId)
                ?.let { unique[it.id] = it }
        }
        val accepted = ArrayList<SentMediaEntry>()
        unique.values.take(MAX_ENTRIES).forEach { entry ->
            val candidate = JSONArray()
            (accepted + entry).forEach { value ->
                candidate.put(JSONObject().put("id", value.id).put("uri", value.uri)
                    .put("name", value.displayName).put("mime", value.mimeType ?: JSONObject.NULL)
                    .put("size", value.sizeBytes).put("time", value.timestamp)
                    .put("conversation", value.conversationId ?: JSONObject.NULL))
            }
            if (candidate.toString().length <= MAX_JSON_LENGTH) accepted.add(entry)
        }
        val array = JSONArray()
        accepted.forEach { entry ->
            array.put(JSONObject().put("id", entry.id).put("uri", entry.uri)
                .put("name", entry.displayName).put("mime", entry.mimeType ?: JSONObject.NULL)
                .put("size", entry.sizeBytes).put("time", entry.timestamp)
                .put("conversation", entry.conversationId ?: JSONObject.NULL))
        }
        return array.toString()
    }

    fun decode(raw: String?): List<SentMediaEntry> {
        if (raw.isNullOrBlank() || raw.length > MAX_JSON_LENGTH) return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val result = LinkedHashMap<String, SentMediaEntry>()
        for (i in 0 until minOf(array.length(), MAX_ENTRIES)) {
            val item = array.optJSONObject(i) ?: continue
            val entry = create(
                item.optString("id"), item.optString("uri"), item.optString("name"),
                if (item.isNull("mime")) null else item.optString("mime"),
                item.optLong("size", -1L), item.optLong("time", 0L),
                if (item.isNull("conversation")) null else item.optString("conversation")
            ) ?: continue
            result[entry.id] = entry
        }
        return result.values.toList()
    }

    fun add(existing: List<SentMediaEntry>, newEntries: List<SentMediaEntry>): List<SentMediaEntry> {
        val merged = LinkedHashMap<String, SentMediaEntry>()
        newEntries.forEach { merged[it.id] = it }
        existing.forEach { if (it.id !in merged) merged[it.id] = it }
        return merged.values.take(MAX_ENTRIES)
    }
}
