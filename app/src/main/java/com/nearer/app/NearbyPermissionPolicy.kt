package com.nearer.app

import android.Manifest

/**
 * Central source of truth for runtime permissions used by nearby discovery.
 *
 * Android 8–12 use location permission for nearby Wi-Fi discovery. Android 12+
 * additionally requires the granular Bluetooth permissions. Android 13+
 * uses NEARBY_WIFI_DEVICES for Wi-Fi discovery instead of location permission.
 */
internal object NearbyPermissionPolicy {
    fun discoveryPermission(sdkInt: Int): String =
        if (sdkInt >= 33) Manifest.permission.NEARBY_WIFI_DEVICES
        else Manifest.permission.ACCESS_FINE_LOCATION

    fun bluetoothPermissions(sdkInt: Int): List<String> =
        if (sdkInt >= 31) listOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT
        ) else emptyList()

    fun runtimePermissions(sdkInt: Int): List<String> =
        requiredPermissions(sdkInt, bluetoothEnabled = true, wifiEnabled = true)

    /**
     * Request only permissions for radios that can currently be used. On
     * Android 12+, Bluetooth permissions cover Bluetooth discovery; the
     * location/Nearby Wi-Fi permission is needed only when Wi-Fi discovery is
     * available. Android 8–11 still need location for nearby radio scanning.
     */
    fun requiredPermissions(
        sdkInt: Int,
        bluetoothEnabled: Boolean,
        wifiEnabled: Boolean
    ): List<String> {
        if (!bluetoothEnabled && !wifiEnabled) return emptyList()
        return buildList {
            addAll(bluetoothPermissions(sdkInt))
            if (sdkInt < 31) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            } else if (wifiEnabled) {
                add(discoveryPermission(sdkInt))
            }
        }
    }
}
