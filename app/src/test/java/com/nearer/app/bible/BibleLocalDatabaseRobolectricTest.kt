package com.nearer.app.bible

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Runs the production SQLiteOpenHelper implementation under Robolectric.
 * These tests do not boot an Android emulator and exercise Android's database API,
 * schema creation, FTS, indexes, transactions and persistence.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BibleLocalDatabaseRobolectricTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var database: BibleLocalDatabase? = null

    @After
    fun cleanUp() {
        database?.close()
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun scriptureFtsAndMultipleWordAlignmentsAreQueryable() {
        val db = openDatabase()
        installFixture(db)

        val matches = db.searchVerses("BSB", "beginning")
        assertEquals(1, matches.size)
        assertEquals("In the beginning God created", matches.single().text)

        db.insertLexicalEntry(lexicalEntry("H7225", BiblicalLanguage.HEBREW, "H7225"))
        db.insertLexicalEntry(lexicalEntry("G746", BiblicalLanguage.GREEK, "G746"))
        db.insertWordOccurrences(
            listOf(
                BibleWordOccurrence("BSB", "GEN", 1, 1, 2, "beginning", null, "H7225", null),
                BibleWordOccurrence("BSB", "GEN", 1, 1, 2, "beginning", null, "G746", null)
            )
        )

        val verse = db.readChapter("BSB", "GEN", 1).single()
        val aligned = db.findAlignedLexicalEntries(verse, "beginning", 2)
        assertEquals(setOf("H7225", "G746"), aligned.mapNotNull { it.strongNumber }.toSet())
        assertEquals("H7225", db.findLexicalEntryByStrong("h7225")?.strongNumber)
    }

    @Test
    fun replacingTranslationClearsItsOldWordAlignmentsAndPackRecords() {
        val db = openDatabase()
        installFixture(db)
        db.insertLexicalEntry(lexicalEntry("H7225", BiblicalLanguage.HEBREW, "H7225"))
        db.insertWordOccurrence(
            BibleWordOccurrence("BSB", "GEN", 1, 1, 2, "beginning", null, "H7225", null)
        )
        db.recordInstalledPack("old-pack", "BSB", 1, 1)

        val verse = db.readChapter("BSB", "GEN", 1).single()
        assertEquals(1, db.findAlignedLexicalEntries(verse, "beginning", 2).size)
        assertEquals(1, db.installedPackCount())

        db.installTranslation(translation(name = "Updated BSB"))

        assertEquals(0, db.findAlignedLexicalEntries(verse, "beginning", 2).size)
        assertEquals(0, db.installedPackCount())
    }

    @Test
    fun failedPackReplacementCanBeRolledBackWithoutLosingInstalledData() {
        val db = openDatabase()
        installFixture(db)
        val originalVerse = db.readChapter("BSB", "GEN", 1).single()

        db.beginPackTransaction()
        try {
            db.installTranslation(translation(name = "Uncommitted replacement"))
            db.insertBook(BibleBook("EXO", "BSB", 2, "Exodus", "OT", 40))
            db.rollbackPackTransaction()
        } catch (failure: Throwable) {
            if (db.writableDatabase.inTransaction()) db.rollbackPackTransaction()
            throw failure
        }

        assertEquals("Test Bible", db.listTranslations().single().name)
        assertEquals(originalVerse.text, db.readChapter("BSB", "GEN", 1).single().text)
        assertTrue(db.listBooks("BSB").none { it.id == "EXO" })
    }

    @Test
    fun databasePersistsAcrossHelperReopenAndPassesIntegrityCheck() {
        val first = openDatabase()
        installFixture(first)
        first.close()
        database = null

        val reopened = openDatabase()
        assertEquals("Test Bible", reopened.listTranslations().single().name)
        assertEquals("In the beginning God created", reopened.readChapter("BSB", "GEN", 1).single().text)
        val integrity = reopened.readableDatabase.rawQuery("PRAGMA integrity_check", null).use { cursor ->
            assertTrue(cursor.moveToFirst())
            cursor.getString(0)
        }
        assertEquals("ok", integrity)
    }

    private fun openDatabase(): BibleLocalDatabase {
        return BibleLocalDatabase(context).also { database = it }
    }

    private fun installFixture(db: BibleLocalDatabase) {
        db.installTranslation(translation())
        db.insertBook(BibleBook("GEN", "BSB", 1, "Genesis", "OT", 50))
        db.insertVerse(BibleVerse("BSB", "GEN", "Genesis", 1, 1, "In the beginning God created"))
    }

    private fun translation(name: String = "Test Bible") = BibleTranslation(
        id = "BSB",
        name = name,
        languageTag = "en",
        languageName = "English",
        abbreviation = "BSB",
        sourceId = "robolectric-test",
        licenseId = "public-domain",
        attribution = "Test fixture"
    )

    private fun lexicalEntry(id: String, language: BiblicalLanguage, strong: String) =
        BibleWordStudyEntry(
            id = id,
            language = language,
            lemma = if (language == BiblicalLanguage.HEBREW) "רֵאשִׁית" else "ἀρχή",
            transliteration = if (language == BiblicalLanguage.HEBREW) "reshit" else "arche",
            pronunciation = null,
            strongNumber = strong,
            partOfSpeech = "noun",
            gloss = "beginning",
            definition = "Beginning or origin.",
            sourceName = "Robolectric test fixture",
            sourceUrl = "https://example.org",
            licenseId = "CC-BY-4.0",
            attribution = "Test attribution"
        )

    companion object {
        private const val DATABASE_NAME = "nearer_word.db"
    }
}
