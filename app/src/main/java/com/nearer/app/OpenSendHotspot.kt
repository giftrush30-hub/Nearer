package com.nearer.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicBoolean
import java.io.Closeable

data class OpenSendHotspotCredentials(
    val ssid: String,
    val password: String?
)

/**
 * Owns a temporary Android local-only hotspot reservation for OpenSend.
 * This does not enable mobile data or provide internet access.
 *
 * The Activity must request the platform's required nearby-Wi-Fi permission
 * before calling start(). Keep this reservation alive for the entire share.
 */
class OpenSendHotspot(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    @Volatile private var reservation: WifiManager.LocalOnlyHotspotReservation? = null
    private val starting = AtomicBoolean(false)
    private val startupResolved = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val startupTimeout = Runnable {
        if (startupResolved.compareAndSet(false, true)) {
            starting.set(false)
            onUnavailableCallback?.invoke("Android is taking too long to prepare the sharing hotspot. Check Wi-Fi, then try again.")
            onUnavailableCallback = null
        }
    }
    @Volatile private var onUnavailableCallback: ((String) -> Unit)? = null

    fun start(
        onReady: (OpenSendHotspotCredentials) -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        check(reservation == null && starting.compareAndSet(false, true)) {
            "OpenSend hotspot is already active or starting."
        }
        startupResolved.set(false)
        onUnavailableCallback = onUnavailable
        mainHandler.postDelayed(startupTimeout, 20_000L)
        val requiredPermissions = listOf(
            Manifest.permission.CHANGE_WIFI_STATE,
            NearbyPermissionPolicy.discoveryPermission(Build.VERSION.SDK_INT)
        )
        val missing = requiredPermissions.filter { permission ->
            ContextCompat.checkSelfPermission(appContext, permission) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            resolveStartupFailure("Allow nearby Wi-Fi access in NeaRer before sharing with a computer.", onUnavailable)
            return
        }
        try {
            wifiManager.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
            override fun onStarted(value: WifiManager.LocalOnlyHotspotReservation) {
                if (!startupResolved.compareAndSet(false, true)) {
                    value.close()
                    return
                }
                mainHandler.removeCallbacks(startupTimeout)
                onUnavailableCallback = null
                starting.set(false)
                reservation = value
                val credentials = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val config = value.softApConfiguration
                        OpenSendHotspotCredentials(
                            ssid = config.ssid?.takeIf { it.isNotBlank() }
                                ?: error("Android did not provide a hotspot name."),
                            password = config.passphrase?.takeIf { it.isNotBlank() }
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        val config = value.wifiConfiguration
                        OpenSendHotspotCredentials(
                            ssid = config?.SSID?.trim('"')?.takeIf { it.isNotBlank() }
                                ?: error("Android did not provide a hotspot name."),
                            password = config?.preSharedKey?.takeIf { it.isNotBlank() }?.trim('"')
                        )
                    }
                } catch (error: Exception) {
                    close()
                    onUnavailable(error.localizedMessage ?: "Android started a hotspot but did not provide connection details.")
                    return
                }
                onReady(credentials)
            }

            override fun onStopped() {
                reservation = null
                onUnavailable("Android stopped the temporary sharing hotspot.")
            }

            override fun onFailed(reason: Int) {
                reservation = null
                val message = when (reason) {
                    ERROR_NO_CHANNEL -> "Wi-Fi is busy. Close other hotspot or Wi-Fi Direct sessions and try again."
                    ERROR_GENERIC -> "Android could not start the temporary sharing hotspot."
                    ERROR_INCOMPATIBLE_MODE -> "This phone is using an incompatible Wi-Fi mode. Turn off its existing hotspot and try again."
                    ERROR_TETHERING_DISALLOWED -> "This phone or its administrator does not allow a local sharing hotspot."
                    else -> "Could not start the sharing hotspot (Android error $reason)."
                }
                resolveStartupFailure(message, onUnavailable)
            }
            }, Handler(Looper.getMainLooper()))
        } catch (_: SecurityException) {
            resolveStartupFailure("Android blocked the temporary sharing hotspot. Allow nearby Wi-Fi access and try again.", onUnavailable)
        } catch (error: Exception) {
            resolveStartupFailure(error.localizedMessage ?: "Android could not prepare the sharing hotspot.", onUnavailable)
        }
    }

    private fun resolveStartupFailure(message: String, callback: (String) -> Unit) {
        if (!startupResolved.compareAndSet(false, true)) return
        mainHandler.removeCallbacks(startupTimeout)
        starting.set(false)
        onUnavailableCallback = null
        callback(message)
    }

    override fun close() {
        mainHandler.removeCallbacks(startupTimeout)
        startupResolved.set(true)
        starting.set(false)
        onUnavailableCallback = null
        try { reservation?.close() } catch (_: Exception) { }
        reservation = null
    }
}
