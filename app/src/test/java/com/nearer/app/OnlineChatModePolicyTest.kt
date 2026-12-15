package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Test

class OnlineChatModePolicyTest {
    @Test
    fun selectingOnlineInChatsEnablesTheGlobalOnlineMode() {
        assertEquals(true, nearerGlobalOnlineModeForChatsSelection("Online"))
    }

    @Test
    fun selectingNearbyInChatsDisablesTheGlobalOnlineMode() {
        assertEquals(false, nearerGlobalOnlineModeForChatsSelection("Nearby"))
    }

    @Test
    fun homeModeChangeSelectsMatchingChatsDefault() {
        assertEquals("Nearby", nearerChatsDefaultModeForGlobalSetting(false))
        assertEquals("Online", nearerChatsDefaultModeForGlobalSetting(true))
    }

    @Test
    fun unknownChatsSelectionSafelyFallsBackToNearby() {
        assertEquals(false, nearerGlobalOnlineModeForChatsSelection("Other"))
    }
}
