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
