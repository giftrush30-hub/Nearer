package com.nearer.app

internal data class StudioVideoTrackSignature(
    val mimeType: String,
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val rotationDegrees: Int,
    val profile: Int,
    val level: Int,
    val colorStandard: Int,
    val colorTransfer: Int,
    val colorRange: Int,
    val codecData0Hash: Int,
    val codecData1Hash: Int
)

internal object StudioVideoTransmuxPlanner {
    fun canTransmux(
        signatures: List<StudioVideoTrackSignature?>,
        clipsAreFullLength: Boolean,
        effectsAreAbsent: Boolean,
        speedIsNormal: Boolean,
        originalQualitySelected: Boolean
    ): Boolean {
        if (signatures.size < 2 || signatures.any { it == null }) return false
        if (!clipsAreFullLength || !effectsAreAbsent || !speedIsNormal || !originalQualitySelected) return false
        val first = signatures.first() ?: return false
        return first.mimeType in setOf("video/avc", "video/hevc") && signatures.all { it == first }
    }
}
