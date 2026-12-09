package com.nearer.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Exercises the production offline dictionary SQLite helper without booting an emulator. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LibraryDictionaryDatabaseRobolectricTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var database: LibraryDictionaryDatabase? = null

    @After
    fun cleanUp() {
        database?.close()
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun packInstallSupportsNormalizedPrefixSearchAndLookupHistory() {
        val db = openDatabase()
        val installed = db.installPack(
            manifestSource = "test dictionary",
            manifestLicense = "CC-BY-4.0",
            manifestAttribution = "Test attribution",
            records = sequenceOf(
                entry("café", "A drink made from roasted coffee beans."),
                entry("resume", "A summary of experience.")
            )
        )

        assertEquals(2, installed)
        val results = db.search("CAFE")
        assertEquals("café", results.single().headword)
        assertTrue(db.history().isEmpty())
        db.findExact("café")
        assertEquals(listOf("café"), db.history())
    }

    @Test
    fun savedWordsAndHistoryPersistAfterDatabaseReopen() {
        val first = openDatabase()
        first.install(sequenceOf(entry("reliable", "Able to be trusted.")))
        first.saveWord("reliable", "Important product principle")
        assertEquals(listOf("reliable"), first.search("reli").map { it.headword })
        assertTrue(first.history().isEmpty())
        first.findExact("reliable")
        first.close()
        database = null

        val reopened = openDatabase()
        assertEquals(listOf("reliable"), reopened.savedWords())
        assertEquals(listOf("reliable"), reopened.history())
        reopened.removeSavedWord("reliable")
        assertTrue(reopened.savedWords().isEmpty())
    }

    @Test
    fun savedWordLearningNotesPersistAndCanBeEdited() {
        val first = openDatabase()
        first.install(sequenceOf(entry("curiosity", "A strong desire to know or learn something.")))
        first.saveWord("curiosity")
        first.updateSavedWordNote("curiosity", "Ask thoughtful questions and keep learning.")
        assertEquals("Ask thoughtful questions and keep learning.", first.savedWordNote("curiosity"))
        first.close()
        database = null

        val reopened = openDatabase()
        assertEquals("Ask thoughtful questions and keep learning.", reopened.savedWordNote("curiosity"))
        reopened.updateSavedWordNote("curiosity", "A better personal reminder.")
        assertEquals("A better personal reminder.", reopened.savedWordNote("curiosity"))
        assertTrue(runCatching {
            reopened.updateSavedWordNote("curiosity", "x".repeat(2_001))
        }.isFailure)
    }

    @Test
    fun reopeningSavedWordFindsExactEntryAndResavingKeepsItsNote() {
        val db = openDatabase()
        db.install(sequenceOf(
            entry("light", "Brightness from a source."),
            entry("lightweight", "Having little weight.")
        ))
        db.saveWord("light")
        db.updateSavedWordNote("light", "Remember the exact meaning.")
        db.saveWord("light")

        assertEquals("light", db.findExact("light")?.headword)
        assertEquals("Brightness from a source.", db.findExact("light")?.definition)
        assertEquals("Remember the exact meaning.", db.savedWordNote("light"))
    }

    @Test
    fun invalidPackEntryRollsBackEarlierRowsInSameImport() {
        val db = openDatabase()
        val failure = runCatching {
            db.installPack(
                manifestSource = "test dictionary",
                manifestLicense = "CC-BY-4.0",
                manifestAttribution = "Test attribution",
                records = sequenceOf(
                    entry("valid", "This row must roll back."),
                    entry("invalid", "")
                )
            )
        }.exceptionOrNull()

        assertTrue("An invalid definition must reject the pack.", failure is IllegalArgumentException)
        assertEquals(0, db.entryCount())
    }

    private fun openDatabase() = LibraryDictionaryDatabase(context).also { database = it }

    private fun entry(word: String, definition: String) = DictionaryDefinition(
        headword = word,
        pronunciation = "",
        partOfSpeech = "noun",
        definition = definition,
        examples = "",
        source = "test dictionary",
        license = "CC-BY-4.0",
        attribution = "Test attribution"
    )

    companion object {
        private const val DATABASE_NAME = "nearer_offline_dictionary.db"
    }
}
