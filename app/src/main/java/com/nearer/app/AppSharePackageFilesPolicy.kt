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
        if (!baseApk.isFile || !baseApk.canRead()) return null
        if (splitApks.any { !it.isFile || !it.canRead() }) return null
        return (listOf(baseApk) + splitApks).distinctBy { it.absolutePath }
    }
}
