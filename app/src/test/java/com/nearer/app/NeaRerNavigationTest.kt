package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerNavigationTest {
    @Test
    fun bottomNavigationMatchesMessagingFirstPhoneDestinations() {
        val destinations = NeaRerNavigation.destinations
        assertEquals(5, destinations.size)
        assertEquals(5, destinations.map { it.id }.distinct().size)
        assertEquals(listOf("home", "chats", "share", "games", "more"), destinations.map { it.id })
        assertEquals(listOf("Home", "Chats", "Share", "Games", "More"), destinations.map { it.label })
    }

    @Test
    fun primaryDestinationsAndSecondaryEcosystemSpacesStayReachable() {
        val destinations = NeaRerNavigation.destinations
        assertTrue(destinations.any { it.id == "home" })
        assertTrue(destinations.any { it.id == "chats" })
        assertTrue(destinations.any { it.id == "share" })
        assertTrue(destinations.any { it.id == "games" })
        assertFalse(destinations.any { it.id == "people" })
        assertTrue(destinations.any { it.id == "more" })
        assertFalse(destinations.any { it.id == "studio" || it.id == "academy" || it.id == "movies" })
    }

    @Test
    fun homeIsTheDefaultDestinationAfterOnboarding() {
        assertEquals("home", NeaRerNavigation.defaultDestinationId)
        assertTrue(NeaRerNavigation.destinations.any { it.id == NeaRerNavigation.defaultDestinationId })
    }
}
