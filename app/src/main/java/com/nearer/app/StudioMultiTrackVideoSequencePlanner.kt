package com.nearer.app

/**
 * Converts validated saved extra-video clips into one stable Media3 input per clip.
 *
 * One input per clip is intentional: opacity and z-order can vary between clips on the
 * same saved row, while every clip keeps its exact timeline start and source trim.
 * This is a planning contract only; callers must still attach the resulting inputs to
 * both preview and export compositions before enabling multi-row rendering.
 */
internal data class StudioVideoSequenceInputPlan(
    val inputId: Int,
    val trackId: String,
    val itemId: String,
    val sourceUri: String,
    val startUs: Long,
    val sourceInUs: Long,
    val sourceOutUs: Long,
    val durationUs: Long,
    val playbackSpeed: Float,
    val opacity: Float,
    val zIndex: Int
)

internal data class StudioVideoSequencePlan(
    val inputs: List<StudioVideoSequenceInputPlan>,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
    val isEmpty: Boolean get() = inputs.isEmpty()
    val requiredInputCount: Int get() = inputs.size
}

/**
 * Assigns deterministic sequence IDs after the existing main/background sequences.
 * Main/crossfade sequence registration and optional replacement background remain owned
 * by the caller, so this planner cannot accidentally shift their established input IDs.
 */
internal object StudioMultiTrackVideoSequencePlanner {
    const val MAX_COMPOSITION_INPUTS = 32

    fun build(
        lanePlan: StudioMultiTrackVideoLanePlan,
        firstInputId: Int,
        existingInputCount: Int = firstInputId
    ): StudioVideoSequencePlan {
        val errors = lanePlan.errors.toMutableList()
        if (firstInputId < 0 || existingInputCount < 0 || firstInputId != existingInputCount) {
            errors += "Extra video inputs must start immediately after the existing composition inputs."
        }
        if (firstInputId !in 0 until MAX_COMPOSITION_INPUTS && lanePlan.windows.isNotEmpty()) {
            errors += "The composition has no remaining visual-input capacity."
        }
        if (existingInputCount + lanePlan.windows.size > MAX_COMPOSITION_INPUTS) {
            errors += "The movie exceeds the 32 visual-input limit."
        }
        if (errors.isNotEmpty()) return StudioVideoSequencePlan(emptyList(), errors.distinct())

        val inputs = lanePlan.windows
            .sortedWith(compareBy<StudioVideoLaneWindow> { it.zIndex }.thenBy { it.startMs }.thenBy { it.itemId })
            .mapIndexed { index, window ->
                val startUs = window.startMs * 1_000L
                val sourceInUs = window.sourceInMs * 1_000L
                val sourceOutUs = window.sourceOutMs * 1_000L
                val durationUs = ((sourceOutUs - sourceInUs).toDouble() / window.playbackSpeed.toDouble()).toLong()
                StudioVideoSequenceInputPlan(
                    inputId = firstInputId + index,
                    trackId = window.trackId,
                    itemId = window.itemId,
                    sourceUri = window.sourceUri,
                    startUs = startUs,
                    sourceInUs = sourceInUs,
                    sourceOutUs = sourceOutUs,
                    durationUs = durationUs,
                    playbackSpeed = window.playbackSpeed,
                    opacity = window.opacity,
                    zIndex = window.zIndex
                )
            }
        return StudioVideoSequencePlan(inputs, emptyList())
    }
}
