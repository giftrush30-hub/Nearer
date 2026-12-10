package com.nearer.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Privacy-limited, offline-first installation measurement.
 *
 * This records one anonymous first-launch event locally. It does not access
 * contacts, messages, files, advertising IDs, location, or hardware identifiers.
 * Uploading is deliberately not configured until NeaRer's reporting endpoint
 * and user-facing privacy notice have been approved.
 */
internal object InstallTelemetryStore {
    private const val PREFS = "nearer_install_telemetry"
    private const val KEY_INSTALL_ID = "anonymous_install_id"
    private const val KEY_FIRST_LAUNCH = "first_launch_utc"
    private const val KEY_PENDING = "pending_events"

    @Synchronized
    fun recordFirstLaunch(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.contains(KEY_FIRST_LAUNCH)) return

        val installId = prefs.getString(KEY_INSTALL_ID, null) ?: UUID.randomUUID().toString()
        val firstLaunchUtc = System.currentTimeMillis()
        val versionName = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()

        val event = JSONObject()
            .put("event", "first_launch")
            .put("install_id", installId)
            .put("occurred_at_utc_ms", firstLaunchUtc)
            .put("app_version", versionName)

        val pending = runCatching {
            JSONArray(prefs.getString(KEY_PENDING, "[]"))
        }.getOrElse { JSONArray() }
        pending.put(event)

        prefs.edit()
            .putString(KEY_INSTALL_ID, installId)
            .putLong(KEY_FIRST_LAUNCH, firstLaunchUtc)
            .putString(KEY_PENDING, pending.toString())
            .apply()
    }

    @Synchronized
    fun pendingEventCount(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return runCatching {
            JSONArray(prefs.getString(KEY_PENDING, "[]")).length()
        }.getOrDefault(0)
    }
}
