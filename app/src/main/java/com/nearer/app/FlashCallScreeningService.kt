package com.nearer.app

import android.content.Context
import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService

/** Normalizes Nigerian local and +234 forms without truncating other countries to the same last ten digits. */
internal object FlashPhoneNumberPolicy {
    fun normalize(value: String): String {
        val digits = value.filter(Char::isDigit)
        return when {
            digits.startsWith("234") && digits.length == 13 -> digits.removePrefix("234")
            digits.startsWith("0") && digits.length == 11 -> digits.drop(1)
            else -> digits
        }
    }
}

/** Screens only the sender explicitly trusted by the device owner. */
class FlashCallScreeningService : CallScreeningService() {
    override fun onScreenCall(details: Call.Details) {
        if (Build.VERSION.SDK_INT < 29) {
            respondToCall(details, CallResponse.Builder().build())
            return
        }
        if (details.callDirection != Call.Details.DIRECTION_INCOMING) return

        val incoming = normalize(details.handle?.schemeSpecificPart.orEmpty())
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val trusted = incoming.isNotBlank() &&
            incoming == normalize(prefs.getString(KEY_TRUSTED_NUMBER, "").orEmpty()) &&
            prefs.getBoolean(KEY_ENABLED, false)

        if (!trusted) {
            respondToCall(details, CallResponse.Builder().build())
            return
        }

        // Silence the trusted signal call. It is not rejected or hidden from call history.
        respondToCall(details, CallResponse.Builder().setSilenceCall(true).build())

        val now = System.currentTimeMillis()
        synchronized(FlashBurstStateLock) {
            val count = FlashBurstPolicy.nextCount(
                previousCount = prefs.getInt(KEY_BURST_COUNT, 0),
                previousSignalAtMillis = prefs.getLong(KEY_LAST_CALL, 0L),
                nowMillis = now,
                burstWindowMillis = BURST_WINDOW_MS,
                maxSignals = MAX_BURST_SIGNALS
            )
            // Persist the burst before scheduling its alarm so a process death cannot
            // leave an alarm pointing at a count that was only queued in memory.
            val persisted = prefs.edit()
                .putInt(KEY_BURST_COUNT, count)
                .putLong(KEY_LAST_CALL, now)
                .commit()
            if (persisted) FlashBurstAlarmScheduler.schedule(this, now + BURST_WINDOW_MS)
        }
    }

    private fun normalize(value: String): String = FlashPhoneNumberPolicy.normalize(value)

    companion object {
        const val PREFS = "nearer_flash"
        const val KEY_TRUSTED_NUMBER = "trusted_number"
        const val KEY_ENABLED = "receiver_enabled"
        const val KEY_BURST_COUNT = "burst_count"
        const val KEY_LAST_CALL = "last_call"
        const val CHANNEL_ID = "nearer_flash_messages"
        const val NOTIFICATION_ID = 7042
        const val BURST_WINDOW_MS = 120_000L
        const val MAX_BURST_SIGNALS = 10
        val FLASH_CODES = mapOf(
            1 to "Call me when you can",
            2 to "Come outside",
            3 to "I'm on my way",
            4 to "I'm waiting for you",
            5 to "Come to Room 8",
            6 to "Come to Room 10",
            7 to "Food is ready",
            8 to "Lecturer is coming",
            9 to "I need help",
            10 to "Please call me immediately"
        )
    }
}
