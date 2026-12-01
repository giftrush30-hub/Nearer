package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioPlatformCompatibilityTest {
    @Test fun android8KeepsRecordingOnPhoneDefaultWithoutCallingUsbRoutingApi() {
        assertFalse(StudioPlatformCompatibility.supportsUsbMediaRecorderRouting(26))
        assertFalse(StudioPlatformCompatibility.supportsUsbMediaRecorderRouting(27))
    }

    @Test fun android9AndLaterCanUsePreferredUsbRecordingDevice() {
        assertTrue(StudioPlatformCompatibility.supportsUsbMediaRecorderRouting(28))
        assertTrue(StudioPlatformCompatibility.supportsUsbMediaRecorderRouting(35))
    }

    @Test fun callScreeningRoleLookupIsRestrictedToAndroid10AndLater() {
        assertFalse(StudioPlatformCompatibility.supportsCallScreeningRole(28))
        assertTrue(StudioPlatformCompatibility.supportsCallScreeningRole(29))
        assertTrue(StudioPlatformCompatibility.supportsCallScreeningRole(35))
    }
}
