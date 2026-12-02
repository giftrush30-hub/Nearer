package com.nearer.app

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
        // Keep this gate defensive even when callers normally obtain signatures from
        // StudioVideoTransmuxProbe: malformed metadata must never reach the copy path.
        if (first.mimeType !in supportedVideoMimeTypes || first.width <= 0 || first.height <= 0) {
            return false
        }
        if (tracks.any { it.width <= 0 || it.height <= 0 }) return false
        return tracks.all { it == first }
    }
}
