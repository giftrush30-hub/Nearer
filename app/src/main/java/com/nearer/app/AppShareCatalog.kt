package com.nearer.app

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

/** Ensures NeaRer can always offer its own installed package from Share → Apps. */
internal object AppShareVisibilityPolicy {
    fun shouldInclude(
        packageName: String,
        isUnmodifiedSystemApp: Boolean,
        ownPackageName: String,
        includeSystemApps: Boolean
    ): Boolean = packageName == ownPackageName || includeSystemApps || !isUnmodifiedSystemApp
}

/**
 * Read-only catalogue and safe APK-set preparation for NeaRer AppShare.
 *
 * This class never installs an application and never copies application-private data.
 * A returned package set contains the installed base APK and every installed split APK.
 */
data class ShareableApp(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val versionCode: Long,
    val isSystemApp: Boolean,
    val packageFiles: List<File>,
    val totalBytes: Long
)

data class PreparedAppPackage(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val versionCode: Long,
    val files: List<File>,
    val totalBytes: Long
)

class AppShareCatalog(context: Context) {
    private val appContext = context.applicationContext
    private val preparedDirectoryName = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

    private fun isPreparedPackageDirectory(file: File): Boolean =
        file.isDirectory && preparedDirectoryName.matches(file.name)
    private val packageManager = appContext.packageManager

    /**
     * Lists packages visible to NeaRer. QUERY_ALL_PACKAGES is required for a complete
     * installed-app catalogue on modern Android and is subject to Google Play policy.
     */
    fun listApps(includeSystemApps: Boolean = false): List<ShareableApp> {
        return packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            .asSequence()
            .filter { app ->
                AppShareVisibilityPolicy.shouldInclude(
                    packageName = app.packageName,
                    isUnmodifiedSystemApp = isUnmodifiedSystemApp(app),
                    ownPackageName = appContext.packageName,
                    includeSystemApps = includeSystemApps
                )
            }
            .mapNotNull(::toShareableApp)
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
            .toList()
    }

    private fun isUnmodifiedSystemApp(app: ApplicationInfo): Boolean {
        val system = app.flags and ApplicationInfo.FLAG_SYSTEM != 0
        val updatedSystem = app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0
        return system && !updatedSystem
    }

    private fun toShareableApp(app: ApplicationInfo): ShareableApp? {
        val base = app.sourceDir?.let(::File) ?: return null
        if (!base.isFile || !base.canRead()) return null

        val splitFiles = app.splitSourceDirs.orEmpty().map(::File)
        // Never silently drop a missing/unreadable split APK. Doing so would
        // create a ZIP that looks shareable but cannot reproduce the installed app.
        val files = AppSharePackageFilesPolicy.readablePackageFiles(base, splitFiles) ?: return null

        val packageInfo = try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(app.packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }

        return ShareableApp(
            packageName = app.packageName,
            label = app.loadLabel(packageManager).toString().ifBlank { app.packageName },
            versionName = packageInfo.versionName,
            versionCode = packageVersionCode(packageInfo),
            isSystemApp = app.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            packageFiles = files,
            totalBytes = files.sumOf { it.length() }
        )
    }

    private fun packageVersionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }

    /**
     * Copies APKs into NeaRer's cache so the existing file-transfer engine can send them.
     * Split APKs remain a set; callers must send all returned files together and preserve
     * their order. The first file is always base.apk.
     */
    /**
     * Remove only old NeaRer-generated share copies. A seven-day retention window
     * leaves ample time for Android's chooser/recipient to read a prepared file,
     * while preventing repeated app exports from permanently growing the cache.
     */
    fun cleanupExpiredPreparedPackages(
        nowMillis: Long = System.currentTimeMillis(),
        retentionMillis: Long = AppShareCacheCleanupPolicy.DEFAULT_RETENTION_MILLIS
    ): Int {
        val root = File(appContext.cacheDir, "appshare")
        if (!root.isDirectory || retentionMillis <= 0L) return 0
        // Prepared package copies live in UUID-named child folders. Never treat
        // the stable "outgoing" or "incoming" transfer directories as disposable
        // prepared-package folders: they may contain a queued source or received app.
        return root.listFiles().orEmpty()
            .filter {
                isPreparedPackageDirectory(it) &&
                    AppShareCacheCleanupPolicy.isExpired(it.lastModified(), nowMillis, retentionMillis)
            }
            .count { it.deleteRecursively() }
    }

    fun preparePackage(app: ShareableApp): PreparedAppPackage {
        require(app.packageFiles.isNotEmpty()) { "This app has no readable installation package." }
        cleanupExpiredPreparedPackages()
        val destination = File(appContext.cacheDir, "appshare/${UUID.randomUUID()}").apply {
            if (!mkdirs()) throw IllegalStateException("Could not prepare the app package.")
        }

        val copied = mutableListOf<File>()
        try {
            app.packageFiles.forEachIndexed { index, source ->
                require(source.isFile && source.canRead()) { "An APK component is no longer available." }
                val targetName = if (index == 0) "base.apk" else "split_${index}.apk"
                val target = File(destination, targetName)
                FileInputStream(source).use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output, 64 * 1024) }
                }
                require(target.length() == source.length()) { "APK preparation was incomplete." }
                copied += target
            }
            return PreparedAppPackage(
                packageName = app.packageName,
                label = app.label,
                versionName = app.versionName,
                versionCode = app.versionCode,
                files = copied,
                totalBytes = copied.sumOf { it.length() }
            )
        } catch (error: Exception) {
            destination.deleteRecursively()
            throw error
        }
    }

    fun clearPreparedPackages() {
        File(appContext.cacheDir, "appshare").listFiles().orEmpty()
            .filter(::isPreparedPackageDirectory)
            .forEach { it.deleteRecursively() }
    }
}
