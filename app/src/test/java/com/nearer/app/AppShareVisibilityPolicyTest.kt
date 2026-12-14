package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppShareVisibilityPolicyTest {
    @Test
    fun alwaysIncludesNeaRerEvenWhenInstalledAsSystemApp() {
        assertTrue(
            AppShareVisibilityPolicy.shouldInclude(
                packageName = "com.nearer.app",
                isUnmodifiedSystemApp = true,
                ownPackageName = "com.nearer.app",
                includeSystemApps = false
            )
        )
    }

    @Test
    fun excludesOtherUnmodifiedSystemAppsByDefault() {
        assertFalse(
            AppShareVisibilityPolicy.shouldInclude(
                packageName = "com.android.settings",
                isUnmodifiedSystemApp = true,
                ownPackageName = "com.nearer.app",
                includeSystemApps = false
            )
        )
    }

    @Test
    fun includesUpdatedSystemAndOrdinaryAppsByDefault() {
        assertTrue(
            AppShareVisibilityPolicy.shouldInclude(
                packageName = "com.example.updated",
                isUnmodifiedSystemApp = false,
                ownPackageName = "com.nearer.app",
                includeSystemApps = false
            )
        )
    }

    @Test
    fun explicitSystemAppSelectionStillIncludesOtherSystemApps() {
        assertTrue(
            AppShareVisibilityPolicy.shouldInclude(
                packageName = "com.android.settings",
                isUnmodifiedSystemApp = true,
                ownPackageName = "com.nearer.app",
                includeSystemApps = true
            )
        )
    }
}
