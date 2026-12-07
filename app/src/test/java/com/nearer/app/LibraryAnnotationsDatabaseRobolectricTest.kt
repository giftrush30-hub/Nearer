package com.nearer.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Covers private PDF/EPUB/text notes and bookmarks in the production SQLite helper. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LibraryAnnotationsDatabaseRobolectricTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var database: LibraryAnnotationsDatabase? = null

    @After
    fun cleanUp() {
        database?.close()
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun savingTheSameBookmarkTwiceUpdatesOneSavedLocation() {
        val db = openDatabase()
        val first = db.save("content://library/book.pdf", "page:4", "BOOKMARK")
        val second = db.save("content://library/book.pdf", "page:4", "BOOKMARK")

        assertEquals(first.id, second.id)
        assertEquals(1, db.list("content://library/book.pdf", "BOOKMARK").size)
    }

    @Test
    fun notesStayAttachedToTheirOwnDocumentPagesAndCanBeEdited() {
        val db = openDatabase()
        val first = db.save("book-a", "page:2", "NOTE", body = "A useful thought")
        val second = db.save("book-a", "page:3", "NOTE", body = "Another thought")
        db.save("book-b", "page:2", "NOTE", body = "A different book")

        assertNotEquals(first.id, second.id)
        assertEquals(2, db.list("book-a", "NOTE").size)
        assertTrue(db.update(first.id, quote = "", body = "Updated thought", colorArgb = 0L))
        assertEquals("Updated thought", db.list("book-a", "NOTE").first { it.id == first.id }.body)

        db.delete(second.id)
        assertEquals(listOf(first.id), db.list("book-a", "NOTE").map { it.id })
    }

    @Test
    fun invalidAnnotationContentIsRejected() {
        val db = openDatabase()
        assertFalse(runCatching {
            db.save("book", "page:1", "UNKNOWN")
        }.isSuccess)
        assertFalse(runCatching {
            db.save("book", "page:1", "NOTE", body = "x".repeat(100_001))
        }.isSuccess)
    }

    private fun openDatabase() = LibraryAnnotationsDatabase(context).also { database = it }

    companion object {
        private const val DATABASE_NAME = "nearer_library_annotations.db"
    }
}
