package com.nearer.app.bible

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BiblePackImporterInstrumentedTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun validPackCommitsBooksAndVerses() {
        val file = createPack()
        val target = RecordingInstallTarget()
        try {
            val result = BiblePackImporter(context, target).import(file)

            assertEquals("test-pack", result.packId)
            assertEquals(1, result.importedVerses)
            assertTrue(target.began)
            assertTrue(target.committed)
            assertFalse(target.rolledBack)
            assertEquals(1, target.books)
            assertEquals(1, target.verses)
        } finally {
            file.delete()
        }
    }

    @Test
    fun checksumMismatchIsRejectedBeforeDatabaseTransactionBegins() {
        val file = createPack(checksumOverride = "0".repeat(64))
        val target = RecordingInstallTarget()
        try {
            val failure = runCatching { BiblePackImporter(context, target).import(file) }.exceptionOrNull()
            assertTrue("Checksum mismatch should be rejected with an argument error.", failure is IllegalArgumentException)

            assertFalse(target.began)
            assertFalse(target.committed)
            assertFalse(target.rolledBack)
        } finally {
            file.delete()
        }
    }

    @Test
    fun targetFailureRollsBackTheStartedPackTransaction() {
        val file = createPack()
        val target = RecordingInstallTarget(failOnVerse = true)
        try {
            val failure = runCatching { BiblePackImporter(context, target).import(file) }.exceptionOrNull()
            assertTrue("The simulated target failure should propagate.", failure is IllegalStateException)

            assertTrue(target.began)
            assertFalse(target.committed)
            assertTrue(target.rolledBack)
        } finally {
            file.delete()
        }
    }

    @Test
    fun failedReplacementPreservesPreviouslyInstalledTranslation() {
        context.deleteDatabase("nearer_word.db")
        val database = BibleLocalDatabase(context)
        val original = createPack()
        val invalidReplacement = createPack(
            duplicateVerse = true,
            translationName = "Replacement That Must Not Commit"
        )
        try {
            val first = BiblePackImporter(context, SqliteBiblePackInstallTarget(database))
                .import(original)
            assertEquals(1, first.importedVerses)
            val originalVerse = database.readChapter("TEST", "GEN", 1).single()
            database.insertLexicalEntry(BibleWordStudyEntry(
                id="H7225",language=BiblicalLanguage.HEBREW,lemma="רֵאשִׁית",transliteration="reshit",
                pronunciation=null,strongNumber="H7225",partOfSpeech="noun",gloss="beginning",
                definition="Beginning or first part.",sourceName="test",sourceUrl="https://example.org",
                licenseId="CC-BY-4.0",attribution="test attribution"
            ))
            database.insertWordOccurrence(BibleWordOccurrence(
                "TEST","GEN",1,1,2,"beginning",null,"H7225",null
            ))

            val failure = runCatching {
                BiblePackImporter(context, SqliteBiblePackInstallTarget(database))
                    .import(invalidReplacement)
            }.exceptionOrNull()
            assertTrue("Duplicate verse should abort replacement.", failure is IllegalArgumentException)

            val installed = database.listTranslations().single { it.id == "TEST" }
            assertEquals("Test English", installed.name)
            val verses = database.readChapter("TEST", "GEN", 1)
            assertEquals(1, verses.size)
            assertEquals("In the beginning.", verses.single().text)
            assertEquals(1, database.findAlignedLexicalEntries(originalVerse, "beginning", 2).size)
        } finally {
            original.delete()
            invalidReplacement.delete()
            database.close()
            context.deleteDatabase("nearer_word.db")
        }
    }

    @Test
    fun unsafeArchivePathIsRejectedBeforeInstallBegins() {
        val file = createPack(includeUnsafeEntry = true)
        val target = RecordingInstallTarget()
        try {
            val failure = runCatching { BiblePackImporter(context, target).import(file) }.exceptionOrNull()
            assertTrue("Unsafe archive paths should be rejected with an argument error.", failure is IllegalArgumentException)

            assertFalse(target.began)
            assertFalse(File(context.cacheDir, "escape.txt").exists())
        } finally {
            file.delete()
        }
    }

    private fun createPack(
        checksumOverride: String? = null,
        includeUnsafeEntry: Boolean = false,
        duplicateVerse: Boolean = false,
        translationName: String = "Test English"
    ): File {
        val verseLine = JSONObject()
            .put("translationId", "TEST")
            .put("bookId", "GEN")
            .put("bookName", "Genesis")
            .put("chapter", 1)
            .put("verse", 1)
            .put("text", "In the beginning.")
            .toString()
        val scripture = (verseLine + "\n" + if (duplicateVerse) verseLine + "\n" else "")
            .toByteArray(Charsets.UTF_8)
        val books = (
            JSONObject()
                .put("bookId", "GEN")
                .put("canonicalNumber", 1)
                .put("name", "Genesis")
                .put("testament", "OT")
                .put("chapterCount", 1)
                .toString() + "\n"
            ).toByteArray(Charsets.UTF_8)
        val checksum = checksumOverride ?: MessageDigest.getInstance("SHA-256")
            .digest(scripture)
            .joinToString("") { "%02x".format(it) }
        val manifest = JSONObject()
            .put("packId", "test-pack")
            .put("version", 1)
            .put("translationId", "TEST")
            .put("translationName", translationName)
            .put("languageTag", "en")
            .put("languageName", "English")
            .put("abbreviation", "TST")
            .put("canonId", "protestant-66")
            .put("sourceId", "nearer-test-fixture")
            .put("licenseId", "public-domain")
            .put("coverage", "PARTIAL")
            .put("bookCount", 1)
            .put("verseCount", if (duplicateVerse) 2 else 1)
            .put("sha256", checksum)
            .put("minimumReaderVersion", 1)
            .put("attribution", "NeaRer test fixture")
            .put("packFileName", "test-pack.zip")
            .toString()
            .toByteArray(Charsets.UTF_8)

        val file = File(context.cacheDir, "nearer-bible-pack-test-${System.nanoTime()}.zip")
        ZipOutputStream(file.outputStream().buffered()).use { zip ->
            writeEntry(zip, "manifest.json", manifest)
            writeEntry(zip, "books.ndjson", books)
            writeEntry(zip, "scripture.ndjson", scripture)
            if (includeUnsafeEntry) writeEntry(zip, "../escape.txt", "not allowed".toByteArray())
        }
        return file
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }

    private class RecordingInstallTarget(
        private val failOnVerse: Boolean = false
    ) : BiblePackInstallTarget {
        var began = false
        var committed = false
        var rolledBack = false
        var books = 0
        var verses = 0

        override fun begin() { began = true }
        override fun installTranslation(manifest: BiblePackManifest) = Unit
        override fun putBook(book: BibleBook) { books++ }
        override fun putVerse(verse: BibleVerse) {
            if (failOnVerse) error("Simulated database write failure.")
            verses++
        }
        override fun commit() { committed = true }
        override fun rollback() { rolledBack = true }
    }
}
