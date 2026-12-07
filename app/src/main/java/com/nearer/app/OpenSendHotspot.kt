package com.nearer.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.RequiresApi
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import java.io.Closeable
import java.util.concurrent.atomic.AtomicBoolean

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
@RequiresApi(Build.VERSION_CODES.O)
class OpenSendHotspot(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var reservation: WifiManager.LocalOnlyHotspotReservation? = null

    private val starting = AtomicBoolean(false)

    @Volatile
    private var activeAttempt: AtomicBoolean? = null

    @Volatile
    private var activeTimeout: Runnable? = null

    fun start(
        onReady: (OpenSendHotspotCredentials) -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        check(reservation == null && starting.compareAndSet(false, true)) {
            "OpenSend hotspot is already active or starting."
        }

        // Keep callback state local to this request. If Android responds after
        // a timeout and the user has retried, the stale callback must not claim
        // the new attempt or replace its hotspot reservation.
        val resolved = AtomicBoolean(false)
        val wasStarted = AtomicBoolean(false)
        activeAttempt = resolved
        val timeout = Runnable {
            if (resolved.compareAndSet(false, true)) {
                starting.set(false)
                activeAttempt = null
                activeTimeout = null
                onUnavailable("Android is taking too long to prepare the sharing hotspot. Check Wi-Fi, then try again.")
            }
        }
        activeTimeout = timeout
        fun resolveFailure(message: String) {
            if (!resolved.compareAndSet(false, true)) return
            mainHandler.removeCallbacks(timeout)
            activeTimeout = null
            starting.set(false)
            activeAttempt = null
            onUnavailable(message)
        }

        mainHandler.postDelayed(timeout, 20_000L)

        val requiredPermissions = listOf(
            Manifest.permission.CHANGE_WIFI_STATE,
            NearbyPermissionPolicy.discoveryPermission(Build.VERSION.SDK_INT)
        )
        val missing = requiredPermissions.filter { permission ->
            ContextCompat.checkSelfPermission(appContext, permission) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            resolveFailure("Allow nearby Wi-Fi access in NeaRer before sharing with another phone or computer.")
            return
        }

        try {
            wifiManager.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(value: WifiManager.LocalOnlyHotspotReservation) {
                    if (!resolved.compareAndSet(false, true)) {
                        // The request timed out or was superseded. Do not leak
                        // a reservation or let an old callback affect a retry.
                        value.close()
                        return
                    }
                    mainHandler.removeCallbacks(timeout)
                    activeTimeout = null
                    starting.set(false)
                    activeAttempt = null
                    reservation = value
                    wasStarted.set(true)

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
                    if (wasStarted.get()) {
                        onUnavailable("Android stopped the temporary sharing hotspot.")
                    } else {
                        resolveFailure("Android stopped preparing the temporary sharing hotspot.")
                    }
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
                    resolveFailure(message)
                }
            }, mainHandler)
        } catch (_: SecurityException) {
            resolveFailure("Android blocked the temporary sharing hotspot. Allow nearby Wi-Fi access and try again.")
        } catch (error: Exception) {
            resolveFailure(error.localizedMessage ?: "Android could not prepare the sharing hotspot.")
        }
    }

    override fun close() {
        activeAttempt?.set(true)
        activeAttempt = null
        activeTimeout?.let(mainHandler::removeCallbacks)
        activeTimeout = null
        starting.set(false)
        try {
            reservation?.close()
        } catch (_: Exception) {
        }
        reservation = null
    }
}
