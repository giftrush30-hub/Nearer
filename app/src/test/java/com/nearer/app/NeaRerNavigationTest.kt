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
        assertEquals(listOf("home", "chats", "share", "games", "people"), destinations.map { it.id })
        assertEquals(listOf("Home", "Chats", "Share", "Games", "People"), destinations.map { it.label })
    }

    @Test
    fun primaryDestinationsAndSecondaryEcosystemSpacesStayReachable() {
        val destinations = NeaRerNavigation.destinations
        assertTrue(destinations.any { it.id == "home" })
        assertTrue(destinations.any { it.id == "chats" })
        assertTrue(destinations.any { it.id == "share" })
        assertTrue(destinations.any { it.id == "games" })
        assertTrue(destinations.any { it.id == "people" })
        assertFalse(destinations.any { it.id == "more" })
        assertFalse(destinations.any { it.id == "studio" || it.id == "academy" || it.id == "movies" })
    }

    @Test
    fun homeNearbyShortcutPromptsForRadiosWhenTheyAreOff() {
        assertEquals(
            "Turn on Wi-Fi and Bluetooth to find nearby phones. No mobile data needed.",
            nearerHomeNearbyHint("NeaRer is ready. Turn on Bluetooth or Wi-Fi to discover nearby people.", connected = false, scanning = false)
        )
        assertEquals(
            "Turn on Wi-Fi and Bluetooth to find nearby phones. No mobile data needed.",
            nearerHomeNearbyHint("Nearby discovery is active. Turn on both Wi-Fi and Bluetooth for the best nearby experience.", connected = false, scanning = false)
        )
    }

    @Test
    fun unrelatedOnlineModeNoticeDoesNotMasqueradeAsNearbyRadioGuidance() {
        assertEquals(
            "Find NeaRer phones close to you.",
            nearerHomeNearbyHint(
                "Online mode selected. Turn on mobile data or connect to Wi-Fi for NeaRer online services.",
                connected = false,
                scanning = false
            )
        )
    }

    @Test
    fun liveNearbyStateTakesPriorityOverSetupHint() {
        assertEquals(
            "You are linked to a nearby NeaRer phone.",
            nearerHomeNearbyHint("Turn on Bluetooth or Wi-Fi", connected = true, scanning = false)
        )
        assertEquals(
            "Looking for nearby NeaRer phones…",
            nearerHomeNearbyHint("Turn on Bluetooth or Wi-Fi", connected = false, scanning = true)
        )
    }

    @Test
    fun globalOfflineModeAlwaysKeepsChatsOnNearby() {
        assertEquals("Nearby", nearerChatsModeForGlobalSetting(onlineMode = false, requestedMode = "Online"))
        assertEquals("Nearby", nearerChatsModeForGlobalSetting(onlineMode = false, requestedMode = "Nearby"))
    }

    @Test
    fun globalOnlineModeAllowsTheChosenChatsRoute() {
        assertEquals("Online", nearerChatsModeForGlobalSetting(onlineMode = true, requestedMode = "Online"))
        assertEquals("Nearby", nearerChatsModeForGlobalSetting(onlineMode = true, requestedMode = "Nearby"))
    }

    @Test
    fun homeIsTheDefaultDestinationAfterOnboarding() {
        assertEquals("home", NeaRerNavigation.defaultDestinationId)
        assertTrue(NeaRerNavigation.destinations.any { it.id == NeaRerNavigation.defaultDestinationId })
    }
}
