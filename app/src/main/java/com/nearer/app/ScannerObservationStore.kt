package com.nearer.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class ScannerObservation(
    val id: String,
    val departmentId: String,
    val title: String,
    val note: String,
    val createdAtMs: Long
)

/** User-authored, text-only observation journal. It does not identify species or diagnose faults. */
internal object ScannerObservationStore {
    private const val PREFS = "nearer_scanner_observations"
    private const val KEY = "items"
    const val MAX_ITEMS = 100

    fun list(context: Context): List<ScannerObservation> = decode(
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
    )

    fun add(context: Context, departmentId: String, title: String, note: String, now: Long = System.currentTimeMillis()): ScannerObservation? {
        val department = departmentId.trim().take(48)
        val safeTitle = title.trim().take(80)
        val safeNote = note.trim().take(1000)
        if (department.isBlank() || department == "health" || safeTitle.isBlank() || safeNote.isBlank()) return null
        val item = ScannerObservation(UUID.randomUUID().toString(), department, safeTitle, safeNote, now.coerceAtLeast(0L))
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY, encode(listOf(item) + list(context).take(MAX_ITEMS - 1))).apply()
        return item
    }

    fun delete(context: Context, id: String): Boolean {
        val current = list(context)
        val updated = current.filterNot { it.id == id }
        if (updated.size == current.size) return false
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, encode(updated)).apply()
        return true
    }

    internal fun encode(items: List<ScannerObservation>): String {
        val array = JSONArray()
        items.asSequence().filter { it.id.isNotBlank() && it.departmentId.isNotBlank() && it.departmentId != "health" && it.title.isNotBlank() && it.note.isNotBlank() }
            .distinctBy { it.id }.take(MAX_ITEMS).forEach {
                array.put(JSONObject().put("id", it.id.take(80)).put("departmentId", it.departmentId.take(48))
                    .put("title", it.title.take(80)).put("note", it.note.take(1000)).put("createdAtMs", it.createdAtMs.coerceAtLeast(0L)))
            }
        return JSONObject().put("version", 1).put("items", array).toString()
    }

    internal fun decode(raw: String?): List<ScannerObservation> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(raw)
            if (root.optInt("version", -1) != 1) return emptyList()
            val array = root.optJSONArray("items") ?: return emptyList()
            buildList {
                val seen = mutableSetOf<String>()
                for (i in 0 until array.length()) {
                    if (size >= MAX_ITEMS) break
                    val item = array.optJSONObject(i) ?: continue
                    val id = item.optString("id").trim().take(80)
                    val department = item.optString("departmentId").trim().take(48)
                    val title = item.optString("title").trim().take(80)
                    val note = item.optString("note").trim().take(1000)
                    if (id.isBlank() || !seen.add(id) || department.isBlank() || department == "health" || title.isBlank() || note.isBlank()) continue
                    add(ScannerObservation(id, department, title, note, item.optLong("createdAtMs", 0L).coerceAtLeast(0L)))
                }
            }
        }.getOrDefault(emptyList())
    }
}
