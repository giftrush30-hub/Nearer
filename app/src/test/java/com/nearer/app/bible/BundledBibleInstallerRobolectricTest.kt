package com.nearer.app.bible

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Verifies that the actual packaged WEBP asset installs locally without network access. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BundledBibleInstallerRobolectricTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var database: BibleLocalDatabase? = null

    @After
    fun cleanUp() {
        database?.close()
        context.deleteDatabase(DATABASE_NAME)
        java.io.File(context.cacheDir, "nearer-word-import").deleteRecursively()
    }

    @Test
    fun bundledBibleInstallsOnceAndIsImmediatelyReadableOffline() {
        context.deleteDatabase(DATABASE_NAME)
        val db = BibleLocalDatabase(context).also { database = it }

        assertTrue("The bundled WEBP asset should install on first use.",
            BundledBibleInstaller.installIfMissing(context, db))
        assertFalse("A second launch must not import the same translation again.",
            BundledBibleInstaller.installIfMissing(context, db))

        val translation = db.listTranslations().single()
        assertEquals("WEBP", translation.id)
        assertEquals("World English Bible", translation.name)
        assertEquals(66, db.listBooks("WEBP").size)

        val verseCount = db.readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM verses WHERE translation_id=?", arrayOf("WEBP")
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            cursor.getInt(0)
        }
        assertEquals(31_098, verseCount)

        val genesis = db.readChapter("WEBP", "GEN", 1)
        assertTrue(genesis.any {
            it.chapter == 1 && it.verse == 1 &&
                it.text.contains("In the beginning", ignoreCase = true)
        })
    }

    companion object {
        private const val DATABASE_NAME = "nearer_word.db"
    }
}
