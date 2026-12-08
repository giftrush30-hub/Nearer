package com.nearer.app

/** Keeps the first-run and returning-user radio prompt predictable and non-repeating. */
internal object NearbyRadioPromptPolicy {
    fun shouldPrompt(
        onboardingComplete: Boolean,
        bluetoothEnabled: Boolean,
        wifiEnabled: Boolean,
        alreadyPrompted: Boolean
    ): Boolean = onboardingComplete && !alreadyPrompted && (!bluetoothEnabled || !wifiEnabled)
}
