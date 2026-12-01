package com.nearer.app

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import android.net.Uri
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryStudyStorageInstrumentedTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun genericBookmarksAreUniquePerDocumentAndLocation() {
        context.deleteDatabase("nearer_library_annotations.db")
        val db = LibraryAnnotationsDatabase(context)
        try {
            db.save("book-a", "chapter1.xhtml#p1", "BOOKMARK")
            db.save("book-a", "chapter1.xhtml#p1", "BOOKMARK")
            db.save("book-b", "chapter1.xhtml#p1", "BOOKMARK")
            assertEquals(2, db.list(kind = "BOOKMARK").size)
            assertEquals(1, db.list("book-a", "BOOKMARK").size)
        } finally {
            db.close()
            context.deleteDatabase("nearer_library_annotations.db")
        }
    }

    @Test
    fun genericHighlightsAndNotesKeepTheirStableLocationAndPrivateText() {
        context.deleteDatabase("nearer_library_annotations.db")
        val db = LibraryAnnotationsDatabase(context)
        try {
            db.save("local-pdf-uri", "page:4", "HIGHLIGHT", quote = "Selected passage", colorArgb = 0xFFFFD12DL)
            db.save("local-pdf-uri", "page:4", "NOTE", body = "My private note")
            val rows = db.list("local-pdf-uri")
            assertEquals(2, rows.size)
            assertTrue(rows.any { it.quote == "Selected passage" && it.locationKey == "page:4" })
            assertTrue(rows.any { it.body == "My private note" && it.kind == "NOTE" })
            val note = rows.single { it.kind == "NOTE" }
            assertTrue(db.update(note.id, quote = "", body = "Edited privately", colorArgb = 0xFF112233L))
            assertEquals("Edited privately", db.list("local-pdf-uri").single { it.kind == "NOTE" }.body)
            db.delete(note.id)
            assertTrue(db.list("local-pdf-uri").none { it.kind == "NOTE" })
        } finally {
            db.close()
            context.deleteDatabase("nearer_library_annotations.db")
        }
    }

    @Test
    fun dictionaryZipImporterChecksExactNdjsonBytesAndRejectsBadDigest() {
        context.deleteDatabase("nearer_offline_dictionary.db")
        val entry = JSONObject().apply {
            put("headword", "reliable")
            put("pronunciation", "")
            put("partOfSpeech", "adjective")
            put("definition", "Able to be trusted.")
            put("examples", "")
        }
        val entries = entry.toString() + "\n"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(entries.toByteArray(Charsets.UTF_8)).joinToString("") { byte -> "%02x".format(byte) }
        fun archive(checksum: String): File {
            val file = File(context.cacheDir, "dictionary-" + checksum.take(8) + ".zip")
            val manifest = JSONObject().apply {
                put("schemaVersion", 1)
                put("source", "NeaRer test fixture")
                put("license", "CC0-1.0")
                put("attribution", "Test fixture")
                put("entryCount", 1)
                put("entriesSha256", checksum)
            }.toString()
            ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(manifest.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("entries.ndjson"))
                zip.write(entries.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            return file
        }
        val db = LibraryDictionaryDatabase(context)
        val bad = archive("0".repeat(64))
        val good = archive(digest)
        try {
            assertTrue(runCatching {
                LibraryDictionaryPackImporter.importFrom(context, Uri.fromFile(bad))
            }.isFailure)
            assertEquals(0, db.entryCount())
            assertEquals(1, LibraryDictionaryPackImporter.importFrom(context, Uri.fromFile(good)))
            assertEquals("reliable", db.search("rel").single().headword)
        } finally {
            bad.delete()
            good.delete()
            db.close()
            context.deleteDatabase("nearer_offline_dictionary.db")
        }
    }

    @Test
    fun dictionaryInstallationIsTransactionalAndRequiresProvenance() {
        context.deleteDatabase("nearer_offline_dictionary.db")
        val db = LibraryDictionaryDatabase(context)
        try {
            val valid = DictionaryDefinition("café", "", "noun", "A coffee shop.", "", "", "", "")
            val failed = runCatching {
                db.installPack(
                    "Test source",
                    "CC-BY-SA",
                    "Attribution",
                    sequenceOf(valid, DictionaryDefinition("invalid", "", "", "Definition", "", "", "", ""))
                )
            }
            assertTrue(failed.isFailure)
            assertEquals(0, db.entryCount())

            val installed = db.installPack("Test source", "CC-BY-SA", "Attribution", sequenceOf(valid))
            assertEquals(1, installed)
            assertEquals("café", db.search("CAFE").single().headword)
            assertTrue(db.search("%").isEmpty())
            db.saveWord("café")
            assertEquals(listOf("café"), db.savedWords())
            assertEquals(listOf("café"), db.history())
        } finally {
            db.close()
            context.deleteDatabase("nearer_offline_dictionary.db")
        }
    }
}
