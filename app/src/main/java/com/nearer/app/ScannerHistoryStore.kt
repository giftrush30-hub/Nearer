package com.nearer.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A privacy-minimal activity record. Health captures and raw scan payloads are never stored here. */
internal data class ScannerHistoryEntry(
    val id: String,
    val departmentId: String,
    val title: String,
    val detail: String,
    val createdAtMs: Long,
    val measurementValue: Double? = null,
    val measurementUnit: String? = null,
    val quality: String? = null,
    val limitation: String? = null
) {
    val summary: String get() = detail
}

internal object ScannerHistoryStore {
    private const val PREFS = "nearer_scanner_history"
    private const val KEY_ENTRIES = "entries"
    const val MAX_ENTRIES = 200
    private val lock = Any()

    fun load(context: Context): List<ScannerHistoryEntry> = synchronized(lock) {
        decode(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ENTRIES, null))
    }

    fun list(context: Context): List<ScannerHistoryEntry> = load(context)

    fun record(
        context: Context,
        departmentId: String,
        title: String,
        detail: String,
        createdAtMs: Long = System.currentTimeMillis(),
        measurementValue: Double? = null,
        measurementUnit: String? = null,
        quality: String? = null,
        limitation: String? = null
    ): ScannerHistoryEntry? = synchronized(lock) {
        val safeDepartment = departmentId.trim().take(48)
        val safeTitle = title.trim().take(80)
        if (safeDepartment.isBlank() || safeDepartment == "health" || safeTitle.isBlank()) return null
        val entry = ScannerHistoryEntry(
            id = UUID.randomUUID().toString(),
            departmentId = safeDepartment,
            title = safeTitle,
            detail = detail.trim().take(160),
            createdAtMs = createdAtMs.coerceAtLeast(0L),
            measurementValue = measurementValue?.takeIf { it.isFinite() },
            measurementUnit = measurementUnit?.trim()?.take(24)?.takeIf { it.isNotBlank() },
            quality = quality?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            limitation = limitation?.trim()?.take(180)?.takeIf { it.isNotBlank() }
        )
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val updated = (listOf(entry) + decode(prefs.getString(KEY_ENTRIES, null)))
            .distinctBy { it.id }
            .take(MAX_ENTRIES)
        prefs.edit().putString(KEY_ENTRIES, encode(updated)).apply()
        entry
    }

    fun delete(context: Context, id: String): Boolean = synchronized(lock) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existing = decode(prefs.getString(KEY_ENTRIES, null))
        val updated = existing.filterNot { it.id == id }
        if (updated.size == existing.size) return false
        prefs.edit().putString(KEY_ENTRIES, encode(updated)).apply()
        true
    }

    fun clear(context: Context) = synchronized(lock) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_ENTRIES).apply()
    }

    internal fun encode(entries: List<ScannerHistoryEntry>): String {
        val array = JSONArray()
        entries.asSequence()
            .filter { it.id.isNotBlank() && it.departmentId.isNotBlank() && it.departmentId != "health" && it.title.isNotBlank() }
            .distinctBy { it.id }
            .take(MAX_ENTRIES)
            .forEach { entry ->
                array.put(JSONObject()
                    .put("id", entry.id.take(80))
                    .put("departmentId", entry.departmentId.take(48))
                    .put("title", entry.title.take(80))
                    .put("detail", entry.detail.take(160))
                    .put("createdAtMs", entry.createdAtMs.coerceAtLeast(0L))
                    .put("measurementValue", entry.measurementValue?.takeIf { it.isFinite() } ?: JSONObject.NULL)
                    .put("measurementUnit", entry.measurementUnit?.take(24) ?: JSONObject.NULL)
                    .put("quality", entry.quality?.take(80) ?: JSONObject.NULL)
                    .put("limitation", entry.limitation?.take(180) ?: JSONObject.NULL))
            }
        return JSONObject().put("version", 2).put("entries", array).toString()
    }

    internal fun decode(raw: String?): List<ScannerHistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(raw)
            if (root.optInt("version", -1) !in 1..2) return emptyList()
            val entries = root.optJSONArray("entries") ?: return emptyList()
            buildList {
                val seen = HashSet<String>()
                for (index in 0 until entries.length()) {
                    if (size >= MAX_ENTRIES) break
                    val item = entries.optJSONObject(index) ?: continue
                    val id = item.optString("id", "").trim().take(80)
                    val department = item.optString("departmentId", "").trim().take(48)
                    val title = item.optString("title", "").trim().take(80)
                    if (id.isBlank() || department.isBlank() || department == "health" || title.isBlank() || !seen.add(id)) continue
                    add(ScannerHistoryEntry(
                        id = id,
                        departmentId = department,
                        title = title,
                        detail = item.optString("detail", item.optString("summary", "")).take(160),
                        createdAtMs = item.optLong("createdAtMs", 0L).coerceAtLeast(0L),
                        measurementValue = if (item.isNull("measurementValue")) null else item.optDouble("measurementValue").takeIf { it.isFinite() },
                        measurementUnit = item.optString("measurementUnit", "").take(24).takeIf { it.isNotBlank() },
                        quality = item.optString("quality", "").take(80).takeIf { it.isNotBlank() },
                        limitation = item.optString("limitation", "").take(180).takeIf { it.isNotBlank() }
                    ))
                }
            }
        }.getOrDefault(emptyList())
    }
}
