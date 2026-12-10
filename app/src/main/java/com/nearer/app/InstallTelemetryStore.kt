package com.nearer.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Privacy-limited, offline-first installation measurement.
 *
 * A pseudonymous first-launch event is stored only after an explicit opt-in.
 * No contacts, messages, files, advertising IDs, location, hardware identifiers,
 * account identity, or raw network addresses are accessed. Uploading is separate.
 */
internal object InstallTelemetryStore {
    private const val PREFS = "nearer_install_telemetry"
    private const val KEY_INSTALL_ID = "anonymous_install_id"
    private const val KEY_FIRST_LAUNCH = "first_launch_utc"
    private const val KEY_PENDING = "pending_events"
    private const val KEY_CONSENT = "analytics_consent"
    private const val CONSENT_VERSION = "nearer-analytics-v1"

    /** Call only from a clear, user-initiated analytics consent choice. */
    @Synchronized
    fun setAnalyticsConsent(context: Context, accepted: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_CONSENT, accepted).commit()
        if (accepted) {
            recordFirstLaunch(context)
        } else {
            // Withdrawal/decline discards queued telemetry and its generated token.
            prefs.edit()
                .remove(KEY_INSTALL_ID)
                .remove(KEY_FIRST_LAUNCH)
                .remove(KEY_PENDING)
                .commit()
        }
    }

    fun hasAnalyticsConsent(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_CONSENT, false)

    @Synchronized
    fun recordFirstLaunch(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_CONSENT, false)) return
        if (prefs.contains(KEY_FIRST_LAUNCH)) return

        val installId = prefs.getString(KEY_INSTALL_ID, null) ?: UUID.randomUUID().toString()
        val firstLaunchUtc = System.currentTimeMillis()
        val packageInfo = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()
        val versionName = packageInfo?.versionName.orEmpty()
        @Suppress("DEPRECATION")
        val versionCode = packageInfo?.versionCode ?: 0

        // Field names intentionally match POST /api/nearer/install.
        val event = JSONObject()
            .put("eventId", UUID.randomUUID().toString())
            .put("eventType", "first_launch")
            .put("installId", installId)
            .put("appVersion", versionName)
            .put("versionCode", versionCode)
            .put("consentVersion", CONSENT_VERSION)
            .put("occurredAtUtcMs", firstLaunchUtc)

        val pending = readPending(prefs)
        pending.put(event)

        prefs.edit()
            .putString(KEY_INSTALL_ID, installId)
            .putLong(KEY_FIRST_LAUNCH, firstLaunchUtc)
            .putString(KEY_PENDING, pending.toString())
            .commit()
    }

    /** Returns a detached snapshot; callers must still check consent before upload. */
    @Synchronized
    fun pendingEvents(context: Context): List<JSONObject> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_CONSENT, false)) return emptyList()
        val pending = readPending(prefs)
        return (0 until pending.length()).mapNotNull { index ->
            pending.optJSONObject(index)?.let { JSONObject(it.toString()) }
        }
    }

    /** Acknowledge only the exact event accepted by the server. */
    @Synchronized
    fun acknowledgeEvent(context: Context, eventId: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_CONSENT, false) || eventId.isBlank()) return false
        val current = readPending(prefs)
        val retained = JSONArray()
        var removed = false
        for (index in 0 until current.length()) {
            val event = current.optJSONObject(index) ?: continue
            if (!removed && event.optString("eventId") == eventId) {
                removed = true
            } else {
                retained.put(event)
            }
        }
        if (removed) prefs.edit().putString(KEY_PENDING, retained.toString()).commit()
        return removed
    }

    @Synchronized
    fun pendingEventCount(context: Context): Int = pendingEvents(context).size

    private fun readPending(prefs: android.content.SharedPreferences): JSONArray =
        runCatching { JSONArray(prefs.getString(KEY_PENDING, "[]")) }
            .getOrElse { JSONArray() }
}
