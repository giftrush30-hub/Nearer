package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class OnlineChatModePolicyTest {
    @Test
    fun offlineMasterModeAlwaysSelectsNearby() {
        assertEquals("Nearby", nearerChatsModeForGlobalSetting(false, "Online"))
        assertEquals("Nearby", nearerChatsModeForGlobalSetting(false, "Nearby"))
    }

    @Test
    fun homeModeChangeSelectsMatchingChatsDefault() {
        assertEquals("Nearby", nearerChatsDefaultModeForGlobalSetting(false))
        assertEquals("Online", nearerChatsDefaultModeForGlobalSetting(true))
    }

    @Test
    fun onlineMasterModeAllowsEitherChatRoute() {
        assertEquals("Online", nearerChatsModeForGlobalSetting(true, "Online"))
        assertEquals("Nearby", nearerChatsModeForGlobalSetting(true, "Nearby"))
    }
}
