package com.nearer.app.bible

import android.content.Context
import java.io.File
import java.io.FileNotFoundException

/**
 * Installs the release-bundled starter Bible on first use, entirely offline.
 *
 * The asset is deliberately optional in development builds until the release
 * content pipeline supplies it. Existing user-installed translations are never
 * replaced, and the pack importer keeps the installation transactional.
 */
internal object BundledBibleInstaller {
    private const val ASSET_NAME = "nearer-word-webp.zip"
    private const val TRANSLATION_ID = "WEBP"
    private const val MAX_PACK_BYTES = 100L * 1024L * 1024L

    fun installIfMissing(context: Context, database: BibleLocalDatabase): Boolean {
        if (database.hasTranslation(TRANSLATION_ID)) return false

        val source = try {
            context.assets.open(ASSET_NAME)
        } catch (_: FileNotFoundException) {
            return false
        }

        val staged = File.createTempFile("nearer-bundled-bible-", ".zip", context.cacheDir)
        try {
            source.use { input ->
                staged.outputStream().buffered().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_PACK_BYTES) { "Bundled Bible pack exceeds the permitted size." }
                        output.write(buffer, 0, count)
                    }
                }
            }
            require(staged.length() > 0L) { "Bundled Bible pack is empty." }
            BiblePackImporter(context, SqliteBiblePackInstallTarget(database)).import(staged)
            return true
        } finally {
            staged.delete()
        }
    }
}
