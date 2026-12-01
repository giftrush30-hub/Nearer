package com.nearer.app.bible

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Exercises the production Bible ZIP importer and transaction contract without an emulator. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BiblePackImporterRobolectricTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val archive = File(context.cacheDir, "bible-pack-import-test.zip")

    @After
    fun cleanUp() {
        archive.delete()
        File(context.cacheDir, "nearer-word-import").deleteRecursively()
    }

    @Test
    fun validPackVerifiesChecksumAndCommitsBooksAndVerses() {
        writePack(checksumOverride = null)
        val target = RecordingInstallTarget()

        val result = BiblePackImporter(context, target).import(archive)

        assertEquals("test-pack", result.packId)
        assertEquals(1, result.importedVerses)
        assertTrue(target.began)
        assertTrue(target.committed)
        assertFalse(target.rolledBack)
        assertEquals(listOf("GEN"), target.books.map { it.id })
        assertEquals("In the beginning", target.verses.single().text)
    }

    @Test
    fun checksumMismatchIsRejectedBeforeAnyDatabaseTransactionBegins() {
        writePack(checksumOverride = "0".repeat(64))
        val target = RecordingInstallTarget()

        val failure = runCatching {
            BiblePackImporter(context, target).import(archive)
        }.exceptionOrNull()

        assertTrue("A checksum mismatch must reject the pack.", failure is IllegalArgumentException)
        assertFalse(target.began)
        assertTrue(target.books.isEmpty())
        assertTrue(target.verses.isEmpty())
    }

    @Test
    fun failureDuringDatabaseWritesInvokesRollback() {
        writePack(checksumOverride = null)
        val target = RecordingInstallTarget(failOnVerse = true)

        val failure = runCatching {
            BiblePackImporter(context, target).import(archive)
        }.exceptionOrNull()

        assertTrue("The injected storage failure should propagate.", failure is IllegalStateException)
        assertTrue(target.began)
        assertFalse(target.committed)
        assertTrue(target.rolledBack)
        assertTrue(target.books.isEmpty())
        assertTrue(target.verses.isEmpty())
    }

    @Test
    fun malformedArchiveEntryIsRejectedWithoutLeavingStagedFiles() {
        writePack(checksumOverride = null, extraPath = "../escape.txt")
        val target = RecordingInstallTarget()

        val failure = runCatching {
            BiblePackImporter(context, target).import(archive)
        }.exceptionOrNull()

        assertTrue("Unexpected archive paths must be rejected.", failure is IllegalArgumentException)
        assertFalse(target.began)
        assertFalse(File(context.cacheDir, "nearer-word-import").listFiles()?.any() == true)
    }

    private fun writePack(checksumOverride: String?, extraPath: String? = null) {
        val books = JSONObject()
            .put("bookId", "GEN")
            .put("canonicalNumber", 1)
            .put("name", "Genesis")
            .put("testament", "OT")
            .put("chapterCount", 50)
            .toString() + "\n"
        val scripture = JSONObject()
            .put("translationId", "TST")
            .put("bookId", "GEN")
            .put("bookName", "Genesis")
            .put("chapter", 1)
            .put("verse", 1)
            .put("text", "In the beginning")
            .toString() + "\n"
        val scriptureBytes = scripture.toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(scriptureBytes).joinToString("") { "%02x".format(it) }
        val manifest = JSONObject()
            .put("packId", "test-pack")
            .put("version", 1)
            .put("translationId", "TST")
            .put("translationName", "Test Bible")
            .put("languageTag", "en")
            .put("languageName", "English")
            .put("abbreviation", "TST")
            .put("canonId", "test-canon")
            .put("sourceId", "test-source")
            .put("licenseId", "public-domain")
            .put("coverage", "PARTIAL")
            .put("bookCount", 1)
            .put("verseCount", 1)
            .put("sha256", checksumOverride ?: digest)
            .put("minimumReaderVersion", 1)
            .put("attribution", "Test attribution")
            .put("packFileName", "test-pack.zip")
            .toString()
            .toByteArray(Charsets.UTF_8)

        FileOutputStream(archive).use { file ->
            ZipOutputStream(file).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(manifest)
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("books.ndjson"))
                zip.write(books.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("scripture.ndjson"))
                zip.write(scriptureBytes)
                zip.closeEntry()
                if (extraPath != null) {
                    zip.putNextEntry(ZipEntry(extraPath))
                    zip.write("unexpected".toByteArray())
                    zip.closeEntry()
                }
            }
        }
    }

    private class RecordingInstallTarget(private val failOnVerse: Boolean = false) : BiblePackInstallTarget {
        var began = false
        var committed = false
        var rolledBack = false
        val books = mutableListOf<BibleBook>()
        val verses = mutableListOf<BibleVerse>()

        override fun begin() { began = true }
        override fun installTranslation(manifest: BiblePackManifest) = Unit
        override fun putBook(book: BibleBook) { books += book }
        override fun putVerse(verse: BibleVerse) {
            if (failOnVerse) throw IllegalStateException("Injected storage failure")
            verses += verse
        }
        override fun commit() { committed = true }
        override fun rollback() { rolledBack = true; books.clear(); verses.clear() }
    }
}
