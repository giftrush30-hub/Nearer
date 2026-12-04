package com.nearer.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Keeps a small on-device record of reports; it does not claim to send them to a server. */
internal object ChatReportStore {
    private const val PREFS = "nearer_chat_safety"
    private const val KEY = "local_reports"
    private const val MAX_REPORTS = 100

    enum class Reason(val label: String) {
        SPAM("Spam"),
        HARASSMENT("Harassment"),
        IMPERSONATION("Pretending to be someone else"),
        UNSAFE_CONTENT("Unsafe content"),
        OTHER("Something else")
    }

    data class Report(val peerId: String, val reason: Reason, val createdAtMillis: Long)

    fun submit(context: Context, peerId: String?, reason: Reason): Boolean {
        val normalized = BlockedPeerPolicy.normalize(peerId) ?: return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val reports = runCatching {
            val raw = prefs.getString(KEY, null) ?: "[]"
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val id = BlockedPeerPolicy.normalize(item.optString("peerId")) ?: return@mapNotNull null
                val savedReason = runCatching { Reason.valueOf(item.optString("reason")) }.getOrNull()
                    ?: return@mapNotNull null
                val time = item.optLong("createdAtMillis", -1L)
                if (time < 0L) null else Report(id, savedReason, time)
            }
        }.getOrDefault(emptyList()).toMutableList()
        reports.add(Report(normalized, reason, System.currentTimeMillis()))
        val encoded = JSONArray().apply {
            reports.takeLast(MAX_REPORTS).forEach { report ->
                put(JSONObject().put("peerId", report.peerId)
                    .put("reason", report.reason.name)
                    .put("createdAtMillis", report.createdAtMillis))
            }
        }
        return prefs.edit().putString(KEY, encoded.toString()).commit()
    }

    fun reports(context: Context): List<Report> = runCatching {
        val array = JSONArray(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]"))
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val id = BlockedPeerPolicy.normalize(item.optString("peerId")) ?: return@mapNotNull null
            val reason = runCatching { Reason.valueOf(item.optString("reason")) }.getOrNull()
                ?: return@mapNotNull null
            val time = item.optLong("createdAtMillis", -1L)
            if (time < 0L) null else Report(id, reason, time)
        }.takeLast(MAX_REPORTS)
    }.getOrDefault(emptyList())
}
