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
        assertEquals(listOf("café"), db.history())
    }

    @Test
    fun savedWordsAndHistoryPersistAfterDatabaseReopen() {
        val first = openDatabase()
        first.install(sequenceOf(entry("reliable", "Able to be trusted.")))
        first.saveWord("reliable", "Important product principle")
        assertEquals(listOf("reliable"), first.search("reli").map { it.headword })
        first.close()
        database = null

        val reopened = openDatabase()
        assertEquals(listOf("reliable"), reopened.savedWords())
        assertEquals(listOf("reliable"), reopened.history())
        reopened.removeSavedWord("reliable")
        assertTrue(reopened.savedWords().isEmpty())
    }

    @Test
    fun savedWordNotesCanBeUpdatedAndPersistAfterDatabaseReopen() {
        val first = openDatabase()
        first.install(sequenceOf(entry("kindness", "The quality of being friendly and considerate.")))
        first.saveWord("kindness")
        first.updateSavedWordNote("kindness", "Remember to practise this every day.")
        assertEquals("Remember to practise this every day.", first.savedWordNote("kindness"))
        first.close()
        database = null

        val reopened = openDatabase()
        assertEquals("Remember to practise this every day.", reopened.savedWordNote("kindness"))
        reopened.updateSavedWordNote("kindness", "A better personal reminder.")
        assertEquals("A better personal reminder.", reopened.savedWordNote("kindness"))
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
