package com.nearer.app

/** Pure timeline gate used before metadata probing for the no-reencode multi-clip join path. */
internal object StudioMovieTransmuxEligibility {
    fun areFullLengthContiguous(clips: List<StudioMovieExportClip>): Boolean {
        if (clips.size < 2) return false
        if (clips.any {
                it.id.isBlank() || it.isImage || it.playbackSpeed != 1f ||
                    it.sourceInMs != 0L || it.sourceDurationMs <= 0L ||
                    it.sourceOutMs != it.sourceDurationMs ||
                    it.fadeInMs != 0L || it.fadeOutMs != 0L
            }) return false
        if (clips.map { it.id }.distinct().size != clips.size) return false
        val ordered = clips.sortedWith(compareBy<StudioMovieExportClip> { it.timelineStartMs }.thenBy { it.id })
        var expectedStartMs = 0L
        return try {
            ordered.all { clip ->
                val contiguous = clip.timelineStartMs == expectedStartMs
                expectedStartMs = Math.addExact(expectedStartMs, clip.sourceDurationMs)
                contiguous
            }
        } catch (_: ArithmeticException) {
            false
        }
    }
}
