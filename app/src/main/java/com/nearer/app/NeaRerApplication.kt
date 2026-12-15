package com.nearer.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Best-effort checker for published, non-draft GitHub releases containing an APK. */
internal object NeaRerReleaseUpdates {
    private const val CHANNEL = "nearer_app_updates"
    private const val ID = 4105
    private const val INTERVAL = 4L * 60L * 60L * 1000L

    fun maybeCheck(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("nearer_release_updates", Context.MODE_PRIVATE)
        if (System.currentTimeMillis() - prefs.getLong("checked_at", 0L) < INTERVAL) return
        val connectivity = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val network = connectivity.activeNetwork ?: return
        val caps = connectivity.getNetworkCapabilities(network) ?: return
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
            !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return
        prefs.edit().putLong("checked_at", System.currentTimeMillis()).apply()

        val releasesPage = BuildConfig.NEARER_RELEASES_URL.trimEnd('/')
        val releasesUri = runCatching { Uri.parse(releasesPage) }.getOrNull() ?: return
        if (releasesUri.scheme != "https" || releasesUri.host != "github.com" ||
            !releasesUri.path.orEmpty().endsWith("/releases")) return
        val apiUrl = "https://api.github.com/repos/" +
            releasesUri.path.orEmpty().removePrefix("/").removeSuffix("/releases") + "/releases/latest"

        Thread({
            try {
                val connection = URL(apiUrl).openConnection() as HttpURLConnection
                val body = try {
                    connection.connectTimeout = 8000
                    connection.readTimeout = 10000
                    connection.setRequestProperty("Accept", "application/vnd.github+json")
                    connection.setRequestProperty("User-Agent", "NeaRer-Android-Updater")
                    if (connection.responseCode != 200) return@Thread
                    connection.inputStream.bufferedReader().use { it.readText() }
                } finally { connection.disconnect() }
                val release = JSONObject(body)
                if (release.optBoolean("draft", true) || release.optBoolean("prerelease", true)) return@Thread
                val version = release.optString("tag_name").removePrefix("v")
                val url = release.optString("html_url")
                val assets = release.optJSONArray("assets") ?: return@Thread
                val hasApk = (0 until assets.length()).any {
                    assets.optJSONObject(it)?.optString("name")?.endsWith(".apk", true) == true
                }
                if (version.isBlank() || !url.startsWith("https://github.com/") || !hasApk) return@Thread
                val current = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
                if (compareVersions(version, current) <= 0 || prefs.getString("notified", "") == version) return@Thread
                notify(app, version, url, release.optString("body"))
                prefs.edit().putString("notified", version).apply()
            } catch (error: Exception) {
                Log.d("NeaRerUpdates", "Release check skipped: ${error.javaClass.simpleName}")
            }
        }, "nearer-release-check").start()
    }

    private fun compareVersions(a: String, b: String): Int {
        val left = a.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val right = b.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(left.size, right.size)) {
            val result = left.getOrElse(i) { 0 }.compareTo(right.getOrElse(i) { 0 })
            if (result != 0) return result
        }
        return 0
    }

    private fun notify(context: Context, version: String, url: String, notes: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "NeaRer updates", NotificationManager.IMPORTANCE_DEFAULT)
        )
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val pending = PendingIntent.getActivity(
            context, ID, Intent(Intent.ACTION_VIEW, Uri.parse(url)),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = android.app.Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.mipmap.ic_nearer)
            .setContentTitle("NeaRer update $version is available")
            .setContentText("Open the official release to review and install.")
            .setStyle(android.app.Notification.BigTextStyle().bigText(notes.take(220).ifBlank {
                "A tested NeaRer update is ready."
            }))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        manager.notify(ID, notification)
    }
}

/** Keeps crash reporting and adds a non-blocking online-only release check on app foreground. */
class NeaRerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NeaRerOnlineApi.configureSessionStore(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: android.app.Activity) {
                NeaRerReleaseUpdates.maybeCheck(this@NeaRerApplication)
            }
            override fun onActivityCreated(a: android.app.Activity, b: android.os.Bundle?) = Unit
            override fun onActivityStarted(a: android.app.Activity) = Unit
            override fun onActivityPaused(a: android.app.Activity) = Unit
            override fun onActivityStopped(a: android.app.Activity) = Unit
            override fun onActivitySaveInstanceState(a: android.app.Activity, b: android.os.Bundle) = Unit
            override fun onActivityDestroyed(a: android.app.Activity) = Unit
        })
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                getSharedPreferences("nearer_diagnostics", MODE_PRIVATE).edit()
                    .putString("nearer_startup_crash", Log.getStackTraceString(error).take(16000))
                    .commit()
            } catch (_: Exception) {
                // Preserve the original crash even if diagnostic storage fails.
            } finally {
                previous?.uncaughtException(thread, error)
            }
        }
    }
}
