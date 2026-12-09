package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyRadioPromptPolicyTest {
    @Test fun asksAfterOnboardingWhenEitherRadioIsOff() {
        assertTrue(NearbyRadioPromptPolicy.shouldPrompt(true, false, true, false))
        assertTrue(NearbyRadioPromptPolicy.shouldPrompt(true, true, false, false))
        assertTrue(NearbyRadioPromptPolicy.shouldPrompt(true, false, false, false))
    }

    @Test fun doesNotAskBeforeOnboardingOrWhenBothRadiosAreReady() {
        assertFalse(NearbyRadioPromptPolicy.shouldPrompt(false, false, false, false))
        assertFalse(NearbyRadioPromptPolicy.shouldPrompt(true, true, true, false))
    }

    @Test fun asksOnlyOnceDuringOneAppSession() {
        assertFalse(NearbyRadioPromptPolicy.shouldPrompt(true, false, false, true))
    }
}

class NearbyStartupPermissionPolicyTest {
    @org.junit.Test fun asksOnlyAfterOnboardingWhenARadioIsAvailable() {
        org.junit.Assert.assertTrue(NearbyStartupPermissionPolicy.shouldRequest(true, true, false, false))
        org.junit.Assert.assertFalse(NearbyStartupPermissionPolicy.shouldRequest(false, true, false, false))
        org.junit.Assert.assertFalse(NearbyStartupPermissionPolicy.shouldRequest(true, false, false, false))
        org.junit.Assert.assertFalse(NearbyStartupPermissionPolicy.shouldRequest(true, true, true, false))
        org.junit.Assert.assertFalse(NearbyStartupPermissionPolicy.shouldRequest(true, true, false, true))
    }
}
