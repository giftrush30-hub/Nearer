package com.nearer.app

import java.io.File

/**
 * Keeps an installed app's base APK and every split APK together.
 *
 * Returning null is safer than exporting a partial package that may appear
 * successful but cannot be installed on the receiving phone.
 */
internal object AppSharePackageFilesPolicy {
    fun readablePackageFiles(baseApk: File, splitApks: List<File>): List<File>? {
        if (!baseApk.isFile || !baseApk.canRead() || baseApk.length() <= 0L) return null
        if (splitApks.any { !it.isFile || !it.canRead() || it.length() <= 0L }) return null
        return (listOf(baseApk) + splitApks).distinctBy { it.absolutePath }
    }
}

/** Age policy for temporary APK copies prepared solely for Android's share sheet. */
internal object AppShareCacheCleanupPolicy {
    const val DEFAULT_RETENTION_MILLIS: Long = 7L * 24L * 60L * 60L * 1000L
    private val preparedDirectoryName = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

    fun isPreparedDirectoryName(name: String): Boolean = preparedDirectoryName.matches(name)

    fun isExpired(lastModifiedMillis: Long, nowMillis: Long, retentionMillis: Long): Boolean {
        if (lastModifiedMillis <= 0L || retentionMillis <= 0L || nowMillis < lastModifiedMillis) return false
        return nowMillis - lastModifiedMillis >= retentionMillis
    }
}
