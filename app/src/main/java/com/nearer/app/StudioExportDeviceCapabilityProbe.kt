package com.nearer.app

import android.content.Context
import android.app.ActivityManager
import android.media.MediaCodecList
import android.os.Build
import android.os.PowerManager
import android.os.StatFs

internal data class StudioExportDeviceSnapshot(
    val supportedH264Heights: Set<Int>,
    val hasH264Encoder: Boolean,
    val availableMemoryBytes: Long,
    val availableStorageBytes: Long,
    val thermalStatus: Int?
)

internal data class StudioExportCapabilityAssessment(
    val canStart: Boolean,
    val recommendedQuality: StudioExportQuality?,
    val errors: List<String>,
    val warnings: List<String>
)

/** Conservative, local-only device probe. No uploads, telemetry or cloud capability checks. */
internal object StudioExportDeviceCapabilityProbe {
    fun inspect(context: Context): StudioExportDeviceSnapshot {
        val supportedHeights = linkedSetOf<Int>()
        var hasEncoder = false
        runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                .filter { it.isEncoder }
                .filter { info -> info.supportedTypes.any { it.equals("video/avc", ignoreCase = true) } }
                .forEach { info ->
                    hasEncoder = true
                    val capabilities = info.getCapabilitiesForType("video/avc").videoCapabilities
                    listOf(480, 720, 1080).forEach { height ->
                        val width = height * 16 / 9
                        val supported = runCatching {
                            capabilities.areSizeAndRateSupported(width, height, 30.0) ||
                                capabilities.areSizeAndRateSupported(height, width, 30.0)
                        }.getOrDefault(false)
                        if (supported) supportedHeights += height
                    }
                }
        }
        val memory = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
            ?.getMemoryInfo(memory)
        val storage = runCatching { StatFs(context.filesDir.absolutePath).availableBytes }
            .getOrDefault(0L)
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.currentThermalStatus
            }.getOrNull()
        } else null
        return StudioExportDeviceSnapshot(
            supportedH264Heights = supportedHeights,
            hasH264Encoder = hasEncoder,
            availableMemoryBytes = memory.availMem,
            availableStorageBytes = storage,
            thermalStatus = thermal
        )
    }
}

/** Pure policy so device capability decisions can be unit tested without Android hardware. */
internal object StudioExportCapabilityPlanner {
    private const val MIB = 1024L * 1024L

    fun assess(
        requested: StudioExportQuality,
        durationMs: Long,
        device: StudioExportDeviceSnapshot,
        requiresVideoEncoding: Boolean = true
    ): StudioExportCapabilityAssessment {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        if (durationMs <= 0L || durationMs > StudioRenderPlanBuilder.MAX_DURATION_MS) {
            errors += "Movie duration is outside the supported export range."
        }
        if (requiresVideoEncoding && requested.targetHeight != null && requested.targetHeight !in device.supportedH264Heights) {
            val lower = StudioExportQuality.values()
                .filter { it.targetHeight != null && it.targetHeight < requested.targetHeight }
                .sortedByDescending { it.targetHeight }
                .firstOrNull { it.targetHeight in device.supportedH264Heights }
            if (lower != null) {
                warnings += "This phone does not report ${requested.targetHeight}p H.264 support. Select ${lower.label} for a supported export size."
                return StudioExportCapabilityAssessment(false, lower, errors, warnings)
            }
            errors += "This phone does not report an H.264 encoder mode for the selected ${requested.label} output."
        }
        if (requiresVideoEncoding && !device.hasH264Encoder) errors += "No local H.264 video encoder was reported by Android."
        if (device.availableMemoryBytes in 1 until 128L * MIB) {
            warnings += "Available memory is low; close other apps before rendering a long movie."
        }
        val estimatedWorkingSpace = 128L * MIB + (durationMs / 60_000L + 1L) * 32L * MIB
        if (device.availableStorageBytes < estimatedWorkingSpace) {
            warnings += "Free storage is below the conservative working-space estimate. Free space before exporting."
        }
        if (device.thermalStatus != null && device.thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE) {
            warnings += "The phone is hot. Let it cool before a long export to reduce throttling or interruption."
        }
        return StudioExportCapabilityAssessment(errors.isEmpty(), null, errors, warnings)
    }
}
