package com.nearer.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

/** Schedules a single final notification after the trusted sender's burst is quiet. */
internal object FlashBurstStateLock

internal object FlashBurstAlarmScheduler {
    private const val REQUEST_CODE = 7043

    fun schedule(context: Context, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, FlashBurstFinalizeReceiver::class.java)
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        val pendingIntent = PendingIntent.getBroadcast(context, REQUEST_CODE, intent, pendingFlags)
        if (Build.VERSION.SDK_INT >= 23) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }
}

class FlashBurstFinalizeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences(FlashCallScreeningService.PREFS, Context.MODE_PRIVATE)
        val completedCount = synchronized(FlashBurstStateLock) {
            val count = prefs.getInt(FlashCallScreeningService.KEY_BURST_COUNT, 0)
            val lastSignalAt = prefs.getLong(FlashCallScreeningService.KEY_LAST_CALL, 0L)
            val now = System.currentTimeMillis()
            if (count <= 0) return
            if (!FlashBurstPolicy.canFinalize(
                    signalCount = count,
                    lastSignalAtMillis = lastSignalAt,
                    nowMillis = now,
                    burstWindowMillis = FlashCallScreeningService.BURST_WINDOW_MS
                )
            ) {
                val remaining = FlashBurstPolicy.remainingQuietMillis(
                    lastSignalAt,
                    now,
                    FlashCallScreeningService.BURST_WINDOW_MS
                )
                FlashBurstAlarmScheduler.schedule(context, now + remaining.coerceAtLeast(1L))
                return
            }
            prefs.edit()
                .putInt(FlashCallScreeningService.KEY_BURST_COUNT, 0)
                .putLong(FlashCallScreeningService.KEY_LAST_CALL, 0L)
                .commit()
            count
        }
        FlashBurstNotificationPublisher.publish(context, completedCount)
    }
}

internal object FlashBurstNotificationPublisher {
    fun publish(context: Context, count: Int) {
        val message = FlashCallScreeningService.FLASH_CODES[count] ?: return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(
                    FlashCallScreeningService.CHANNEL_ID,
                    "NeaRer Flash",
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }
        val notification = NotificationCompat.Builder(context, FlashCallScreeningService.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setContentTitle("NeaRer Flash")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .build()
        manager.notify(FlashCallScreeningService.NOTIFICATION_ID, notification)
    }
}
