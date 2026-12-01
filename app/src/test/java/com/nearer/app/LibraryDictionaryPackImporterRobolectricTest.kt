package com.nearer.app

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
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

/** Validates the ZIP/content-resolver boundary as well as the production SQLite importer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LibraryDictionaryPackImporterRobolectricTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val database = LibraryDictionaryDatabase(context)
    private val archive = File(context.cacheDir, "dictionary-import-test.zip")

    @After
    fun cleanUp() {
        database.close()
        context.deleteDatabase(DATABASE_NAME)
        archive.delete()
    }

    @Test
    fun validChecksummedPackImportsThroughContentResolver() {
        writePack(checksumOverride = null)

        val imported = LibraryDictionaryPackImporter(context).import(Uri.fromFile(archive))

        assertEquals(2, imported)
        val result = database.search("OFF")
        assertEquals("offline", result.single().headword)
        assertEquals("A resource available without a network connection.", result.single().definition)
        assertEquals("test source", result.single().source)
        assertEquals("CC-BY-4.0", result.single().license)
        assertEquals("Test attribution", result.single().attribution)
    }

    @Test
    fun invalidChecksumDoesNotReplacePreviouslyInstalledDictionaryData() {
        database.install(sequenceOf(definition("trusted", "Previously installed entry.")))
        writePack(checksumOverride = "0".repeat(64))

        val failure = runCatching {
            LibraryDictionaryPackImporter(context).import(Uri.fromFile(archive))
        }.exceptionOrNull()

        assertTrue("A checksum mismatch must reject the pack.", failure is IllegalArgumentException)
        assertEquals(listOf("trusted"), database.search("trust").map { it.headword })
        assertEquals(1, database.entryCount())
    }

    @Test
    fun unsafeArchivePathIsRejectedBeforeDatabaseMutation() {
        writePack(checksumOverride = null, manifestPath = "../manifest.json")

        val failure = runCatching {
            LibraryDictionaryPackImporter(context).import(Uri.fromFile(archive))
        }.exceptionOrNull()

        assertTrue("Traversal paths must be rejected.", failure is IllegalArgumentException)
        assertEquals(0, database.entryCount())
    }

    private fun writePack(checksumOverride: String?, manifestPath: String = "manifest.json") {
        val entries = buildString {
            append(JSONObject()
                .put("headword", "offline")
                .put("pronunciation", "")
                .put("partOfSpeech", "adjective")
                .put("definition", "A resource available without a network connection.")
                .put("examples", "")
                .toString())
            append('\n')
            append(JSONObject()
                .put("headword", "reliable")
                .put("pronunciation", "")
                .put("partOfSpeech", "adjective")
                .put("definition", "Able to be trusted.")
                .put("examples", "")
                .toString())
            append('\n')
        }.toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(entries).joinToString("") { "%02x".format(it) }
        val manifest = JSONObject()
            .put("schemaVersion", 1)
            .put("source", "test source")
            .put("license", "CC-BY-4.0")
            .put("attribution", "Test attribution")
            .put("entryCount", 2)
            .put("entriesSha256", checksumOverride ?: digest)
            .toString()
            .toByteArray(Charsets.UTF_8)

        FileOutputStream(archive).use { file ->
            ZipOutputStream(file).use { zip ->
                zip.putNextEntry(ZipEntry(manifestPath))
                zip.write(manifest)
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("entries.ndjson"))
                zip.write(entries)
                zip.closeEntry()
            }
        }
    }

    private fun definition(word: String, text: String) = DictionaryDefinition(
        headword = word,
        pronunciation = "",
        partOfSpeech = "noun",
        definition = text,
        examples = "",
        source = "existing source",
        license = "CC-BY-4.0",
        attribution = "Existing attribution"
    )

    companion object {
        private const val DATABASE_NAME = "nearer_offline_dictionary.db"
    }
}
