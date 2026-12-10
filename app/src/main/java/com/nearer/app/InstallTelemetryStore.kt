package com.nearer.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Privacy-limited, offline-first installation measurement.
 *
 * This stores a pseudonymous first-launch event only after the user opts in.
 * It does not access contacts, messages, files, advertising IDs, location,
 * hardware identifiers, account identity, or raw network addresses. Uploading
 * remains separate and must occur only after explicit consent.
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
        prefs.edit().putBoolean(KEY_CONSENT, accepted).apply()
        if (accepted) recordFirstLaunch(context)
        else {
            // If the user declines, discard queued telemetry and its generated token.
            prefs.edit()
                .remove(KEY_INSTALL_ID)
                .remove(KEY_FIRST_LAUNCH)
                .remove(KEY_PENDING)
                .apply()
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
        val versionName = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()

        val event = JSONObject()
            .put("event", "first_launch")
            .put("install_id", installId)
            .put("occurred_at_utc_ms", firstLaunchUtc)
            .put("app_version", versionName)
            .put("consent_version", CONSENT_VERSION)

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
