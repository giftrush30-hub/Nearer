package com.nearer.app

/** Demux-level evidence collected from a finished local MP4 track. */
internal data class StudioMp4TrackSampleSummary(
    val mimeType: String,
    val sampleCount: Long,
    val firstPresentationTimeUs: Long,
    val lastPresentationTimeUs: Long,
    val timestampsStrictlyIncreasing: Boolean
)

/**
 * Checks the sample timeline after MediaMuxer has written the final container.
 *
 * This verifies that Android can parse both tracks and walk their sample timestamps. It is not
 * a codec decode or visual playback test; those remain separate device acceptance checks.
 */
internal object StudioMp4TrackSampleValidator {
    fun validate(
        summary: StudioMp4TrackSampleSummary,
        requiredMimePrefix: String
    ): List<String> = buildList {
        if (!summary.mimeType.startsWith(requiredMimePrefix)) {
            add("The finished MP4 contains an unexpected ${requiredMimePrefix} track type.")
        }
        if (summary.sampleCount <= 0L) {
            add("The finished ${requiredMimePrefix} track contains no media samples.")
        }
        if (summary.firstPresentationTimeUs < 0L || summary.lastPresentationTimeUs < 0L) {
            add("The finished ${requiredMimePrefix} track contains an invalid presentation timestamp.")
        }
        if (summary.sampleCount > 0L &&
            summary.lastPresentationTimeUs < summary.firstPresentationTimeUs) {
            add("The finished ${requiredMimePrefix} track ends before its first sample.")
        }
        if (!summary.timestampsStrictlyIncreasing) {
            add("The finished ${requiredMimePrefix} track contains duplicate or out-of-order sample timestamps.")
        }
    }
}
