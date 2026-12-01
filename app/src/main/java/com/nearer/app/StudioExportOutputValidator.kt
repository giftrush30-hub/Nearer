package com.nearer.app

internal data class StudioExportOutputFacts(
    val isMp4: Boolean,
    val videoWidth: Int,
    val videoHeight: Int,
    val durationMs: Long
)

internal object StudioExportOutputValidator {
    fun validate(
        facts: StudioExportOutputFacts,
        minimumDurationMs: Long,
        expectedHeight: Int? = null
    ): List<String> = buildList {
        if (!facts.isMp4) add("The finished file is not a valid MP4 container.")
        if (facts.videoWidth <= 0 || facts.videoHeight <= 0) add("The finished movie has no readable video dimensions.")
        if (facts.durationMs <= 0L || facts.durationMs + 250L < minimumDurationMs) {
            add("The finished movie is shorter than the edited timeline.")
        }
        if (expectedHeight != null && facts.videoHeight != expectedHeight) {
            add("The device did not produce the selected " + expectedHeight + "p output height.")
        }
    }
}
