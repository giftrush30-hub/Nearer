package com.nearer.app

internal enum class StudioExportQuality(
    val label: String,
    val targetHeight: Int?,
    val targetBitrate: Int?
) {
    ORIGINAL("Original", null, null),
    SD_480("480p", 480, 1_800_000),
    HD_720("720p", 720, 4_000_000),
    FULL_HD_1080("1080p", 1080, 8_000_000)
}
