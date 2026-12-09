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

/** Requests Android nearby permissions once setup and at least one radio are ready. */
internal object NearbyStartupPermissionPolicy {
    fun shouldRequest(
        onboardingComplete: Boolean,
        radioAvailable: Boolean,
        permissionsGranted: Boolean,
        alreadyRequested: Boolean
    ): Boolean = onboardingComplete && radioAvailable && !permissionsGranted && !alreadyRequested
}
