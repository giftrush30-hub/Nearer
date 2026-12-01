package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryDictionaryNormalizationTest {
    @Test fun normalizesCaseAndDiacriticsForOfflinePrefixLookup() {
        assertEquals("cafe", LibraryDictionaryDatabase.normalize("CAFÉ"))
        assertEquals("resume", LibraryDictionaryDatabase.normalize("Résumé"))
    }
    @Test fun preservesWordSeparators() {
        assertEquals("mother-in-law", LibraryDictionaryDatabase.normalize("Mother-in-Law"))
    }
}
