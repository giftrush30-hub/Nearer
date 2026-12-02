package com.nearer.app

internal data class StudioExportOutputFacts(
    val isMp4: Boolean,
    val videoWidth: Int,
    val videoHeight: Int,
    val durationMs: Long,
    val rotationDegrees: Int = 0
)

internal object StudioExportOutputValidator {
    fun validate(
        facts: StudioExportOutputFacts,
        minimumDurationMs: Long,
        expectedHeight: Int? = null
    ): List<String> = buildList {
        if (!facts.isMp4) add("The finished file is not a valid MP4 container.")
        if (facts.videoWidth <= 0 || facts.videoHeight <= 0) add("The finished movie has no readable video dimensions.")
        // Compare the positive difference instead of adding the tolerance to duration:
        // durationMs + 250 can overflow for corrupt/extreme metadata values.
        val isTooShort = facts.durationMs <= 0L ||
            (facts.durationMs < minimumDurationMs &&
                minimumDurationMs - facts.durationMs > DURATION_ROUNDING_TOLERANCE_MS)
        if (isTooShort) add("The finished movie is shorter than the edited timeline.")
        val displayHeight = if (facts.rotationDegrees % 180 != 0) facts.videoWidth else facts.videoHeight
        if (expectedHeight != null && displayHeight != expectedHeight) {
            add("The device did not produce the selected " + expectedHeight + "p output height.")
        }
    }

    private const val DURATION_ROUNDING_TOLERANCE_MS = 250L
}
