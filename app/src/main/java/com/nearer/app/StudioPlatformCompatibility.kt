package com.nearer.app

/** Platform API gates for optional Studio and Flash capabilities. */
internal object StudioPlatformCompatibility {
    fun supportsUsbMediaRecorderRouting(sdkInt: Int): Boolean = sdkInt >= 28

    fun supportsCallScreeningRole(sdkInt: Int): Boolean = sdkInt >= 29
}
