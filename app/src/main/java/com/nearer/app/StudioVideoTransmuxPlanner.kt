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
    private val supportedVideoMimeTypes = setOf("video/avc", "video/hevc")

    fun canTransmux(
        signatures: List<StudioVideoTrackSignature?>,
        clipsAreFullLength: Boolean,
        effectsAreAbsent: Boolean,
        speedIsNormal: Boolean,
        originalQualitySelected: Boolean
    ): Boolean {
        if (signatures.size < 2 || signatures.any { it == null }) return false
        if (!clipsAreFullLength || !effectsAreAbsent || !speedIsNormal || !originalQualitySelected) return false
        val tracks = signatures.filterNotNull()
        val first = tracks.firstOrNull() ?: return false
        // Keep this gate defensive even when callers normally obtain signatures from the
        // media probe: malformed metadata must never reach the copy/transmux path.
        if (first.mimeType !in supportedVideoMimeTypes || first.width <= 0 || first.height <= 0) {
            return false
        }
        // Missing frame cadence/profile metadata is not enough evidence for a stream-copy join.
        if (tracks.any { it.width <= 0 || it.height <= 0 || it.frameRate <= 0 || it.profile < 0 || it.level < 0 }) return false
        return tracks.all { it == first }
    }
}
