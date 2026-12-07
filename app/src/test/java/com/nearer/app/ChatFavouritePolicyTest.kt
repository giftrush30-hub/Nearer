package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatFavouritePolicyTest {
    @Test fun addsAndRemovesFavouriteConversation() {
        val saved = ChatFavouritePolicy.toggle(emptySet(), "PEER123")
        assertEquals(setOf("PEER123"), saved)
        assertEquals(emptySet<String>(), ChatFavouritePolicy.toggle(saved, "PEER123"))
    }

    @Test fun comparesStableIdsWithoutChangingTheirCase() {
        assertTrue(ChatFavouritePolicy.isFavourite("PEER123", setOf("PEER123")))
        assertFalse(ChatFavouritePolicy.isFavourite("PEER456", setOf("PEER123")))
    }

    @Test fun rejectsBlankWhitespaceAndOverlongIds() {
        assertEquals(emptySet<String>(), ChatFavouritePolicy.toggle(emptySet(), null))
        assertEquals(emptySet<String>(), ChatFavouritePolicy.toggle(emptySet(), " "))
        assertEquals(emptySet<String>(), ChatFavouritePolicy.toggle(emptySet(), "bad id"))
        assertEquals(emptySet<String>(), ChatFavouritePolicy.toggle(emptySet(), "x".repeat(129)))
    }
}
