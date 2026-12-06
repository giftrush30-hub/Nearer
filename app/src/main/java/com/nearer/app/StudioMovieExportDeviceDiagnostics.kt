package com.nearer.app

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager

internal data class StudioMovieDeviceSnapshot(
    val availableMemoryBytes: Long,
    val thermalStatus: Int?
)

internal object StudioMovieExportDeviceDiagnostics {
    fun capture(context: Context): StudioMovieDeviceSnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memory)
        val thermal = if (Build.VERSION.SDK_INT >= 29) {
            runCatching { (context.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus }.getOrNull()
        } else null
        return StudioMovieDeviceSnapshot(memory.availMem, thermal)
    }
}
