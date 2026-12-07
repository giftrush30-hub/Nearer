package com.nearer.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class ScannerHistoryEntry(
    val id: String,
    val departmentId: String,
    val title: String,
    val summary: String,
    val createdAtMs: Long
)

/**
 * Small, on-device history for non-health scanner activities.
 * Health measurements and health-screening results must never be written here.
 */
internal object ScannerHistoryStore {
    private const val PREFS_NAME = "nearer_scanner_history"
    private const val KEY_ENTRIES = "entries"
    private const val MAX_ENTRIES = 200

    fun record(
        context: Context,
        departmentId: String,
        title: String,
        summary: String,
        now: Long = System.currentTimeMillis()
    ): ScannerHistoryEntry? {
        val department = departmentId.trim().take(48)
        val safeTitle = title.trim().take(100)
        val safeSummary = summary.trim().take(240)
        if (department.isBlank() || department == "health" ||
            safeTitle.isBlank() || safeSummary.isBlank()
        ) return null

        val entry = ScannerHistoryEntry(
            id = UUID.randomUUID().toString(),
            departmentId = department,
            title = safeTitle,
            summary = safeSummary,
            createdAtMs = now.coerceAtLeast(0L)
        )
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = list(context).let { listOf(entry) + it }.take(MAX_ENTRIES)
        preferences.edit().putString(KEY_ENTRIES, encode(updated)).apply()
        return entry
    }

    fun list(context: Context): List<ScannerHistoryEntry> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ENTRIES, null)
        return decode(raw)
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().remove(KEY_ENTRIES).apply()
    }

    internal fun encode(entries: List<ScannerHistoryEntry>): String {
        val array = JSONArray()
        entries.asSequence()
            .filter {
                it.id.isNotBlank() && it.departmentId.isNotBlank() &&
                    it.departmentId != "health" && it.title.isNotBlank() &&
                    it.summary.isNotBlank()
            }
            .distinctBy { it.id }
            .take(MAX_ENTRIES)
            .forEach { entry ->
                array.put(
                    JSONObject()
                        .put("id", entry.id.take(80))
                        .put("departmentId", entry.departmentId.take(48))
                        .put("title", entry.title.take(100))
                        .put("summary", entry.summary.take(240))
                        .put("createdAtMs", entry.createdAtMs.coerceAtLeast(0L))
                )
            }
        return JSONObject().put("version", 1).put("entries", array).toString()
    }

    internal fun decode(raw: String?): List<ScannerHistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(raw)
            if (root.optInt("version", -1) != 1) return emptyList()
            val array = root.optJSONArray("entries") ?: return emptyList()
            buildList {
                val seen = mutableSetOf<String>()
                for (index in 0 until array.length()) {
                    if (size >= MAX_ENTRIES) break
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id").trim().take(80)
                    val department = item.optString("departmentId").trim().take(48)
                    val title = item.optString("title").trim().take(100)
                    val summary = item.optString("summary").trim().take(240)
                    if (id.isBlank() || !seen.add(id) || department.isBlank() ||
                        department == "health" || title.isBlank() || summary.isBlank()
                    ) continue
                    add(
                        ScannerHistoryEntry(
                            id = id,
                            departmentId = department,
                            title = title,
                            summary = summary,
                            createdAtMs = item.optLong("createdAtMs", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
