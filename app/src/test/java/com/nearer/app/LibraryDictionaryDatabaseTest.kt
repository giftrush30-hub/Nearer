package com.nearer.app

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LibraryDictionaryDatabaseTest {
    private lateinit var context: Context
    private lateinit var database: LibraryDictionaryDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase("nearer_offline_dictionary.db")
        database = LibraryDictionaryDatabase(context)
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase("nearer_offline_dictionary.db")
    }

    private fun installSampleWords() {
        database.installPack(
            manifestSource = "NeaRer dictionary test fixture",
            manifestLicense = "Test-only",
            manifestAttribution = "NeaRer automated tests",
            records = sequenceOf(
                DictionaryDefinition("anchor", "", "noun", "A heavy object used to hold a boat in place.", "", "", "", ""),
                DictionaryDefinition("ancient", "", "adjective", "Very old; belonging to the distant past.", "", "", "", ""),
                DictionaryDefinition("bright", "", "adjective", "Giving out or reflecting much light.", "", "", "", "")
            )
        )
    }

    @Test
    fun searchPrefersPrefixMatchesAndFallsBackToContainedText() {
        installSampleWords()

        assertEquals(listOf("ancient", "anchor"), database.search("an").map { it.headword })
        assertEquals(listOf("ancient"), database.search("cient").map { it.headword })
    }

    @Test
    fun typingSearchDoesNotFillRecentHistoryUntilAWordIsOpened() {
        installSampleWords()

        database.search("an")
        assertTrue(database.history().isEmpty())

        database.findExact("ancient")
        assertEquals(listOf("ancient"), database.history())
    }

    @Test
    fun explicitLookupCanBeRecordedAndAppearsInHistory() {
        installSampleWords()

        database.recordLookup("bright")

        assertEquals(listOf("bright"), database.history())
    }
}
