package com.nearer.app

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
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
        } finally {
            db.close()
            context.deleteDatabase("nearer_library_annotations.db")
        }
    }

    @Test
    fun dictionaryInstallationIsTransactionalAndRequiresProvenance() {
        context.deleteDatabase("nearer_offline_dictionary.db")
        val db = LibraryDictionaryDatabase(context)
        try {
            val valid = DictionaryDefinition("café", "", "noun", "A coffee shop.", "", "", "", "")
            val failed = runCatching { db.installPack("Test source", "CC-BY-SA", "Attribution", sequenceOf(valid,
                DictionaryDefinition("invalid", "", "", "Definition", "", "", "", ""))) }
            assertTrue(failed.isFailure)
            assertEquals(0, db.entryCount())

            val installed = db.installPack("Test source", "CC-BY-SA", "Attribution", sequenceOf(valid))
            assertEquals(1, installed)
            assertEquals("café", db.search("CAFE").single().headword)
            db.saveWord("café")
            assertEquals(listOf("café"), db.savedWords())
            assertEquals(listOf("café"), db.history())
        } finally {
            db.close()
            context.deleteDatabase("nearer_offline_dictionary.db")
        }
    }
}
