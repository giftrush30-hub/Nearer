package com.nearer.app

/** Deterministic readiness gate shared by Activity/service lifecycle and JVM tests. */
internal object NearbyServiceStartPolicy {
    /** Android 8–11 require Location services enabled for nearby radio discovery. */
    fun requiresLocationServices(sdkInt: Int): Boolean = sdkInt <= 30

    fun shouldStartDiscovery(
        onboardingComplete: Boolean,
        permissionsGranted: Boolean,
        radioAvailable: Boolean,
        sdkInt: Int,
        locationServicesEnabled: Boolean
    ): Boolean = onboardingComplete && permissionsGranted && radioAvailable &&
        (!requiresLocationServices(sdkInt) || locationServicesEnabled)

    /**
     * A sticky service restart is legitimate only while the user-enabled nearby
     * feature is still active. An explicit start remains authoritative.
     */
    fun shouldKeepForegroundService(explicitStart: Boolean, persistedActive: Boolean): Boolean =
        explicitStart || persistedActive
}
