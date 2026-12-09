package com.nearer.app

/** Complete compositor additions for secondary video clips after the existing visual inputs. */
internal data class StudioMultiTrackVideoCompositorPlan(
    val layouts: List<StudioCompositorLayerLayout>,
    val visibilityWindowsByInputId: Map<Int, StudioCompositorVisibilityWindow>,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

/**
 * Combines established main/crossfade/background layouts with secondary video clips.
 * Extra clips are placed above every existing visual layer, while their alpha is zero
 * outside their own timeline interval so their leading/trailing sequence gaps stay clear.
 */
internal object StudioMultiTrackVideoCompositorPlanner {
    fun build(
        baseInputCount: Int,
        baseLayouts: List<StudioCompositorLayerLayout>,
        extraVideoPlan: StudioVideoSequencePlan
    ): StudioMultiTrackVideoCompositorPlan {
        val errors = extraVideoPlan.errors.toMutableList()
        if (baseInputCount < 1) errors += "The movie must register at least one base visual input."
        if (baseInputCount + extraVideoPlan.requiredInputCount > StudioMultiTrackVideoSequencePlanner.MAX_COMPOSITION_INPUTS) {
            errors += "The movie exceeds the 32 visual-input limit."
        }

        val baseIds = baseLayouts.map { it.inputId }
        if (baseIds.distinct().size != baseIds.size) errors += "Base composition layout contains duplicate input IDs."
        if (baseIds.any { it !in 0 until baseInputCount }) {
            errors += "Base composition layouts refer to an input that is not registered."
        }
        if (extraVideoPlan.inputs.any { it.inputId !in baseInputCount until StudioMultiTrackVideoSequencePlanner.MAX_COMPOSITION_INPUTS }) {
            errors += "An extra video layer is assigned outside the available composition input range."
        }
        if (errors.isNotEmpty()) return StudioMultiTrackVideoCompositorPlan(emptyList(), emptyMap(), errors.distinct())

        val suppliedBase = baseLayouts.associateBy { it.inputId }
        val baseZ = (0 until baseInputCount).map { inputId ->
            suppliedBase[inputId]?.zIndex ?: StudioGpuMedia3ZOrder.defaultSourceOverZIndex(inputId)
        }
        val highestBaseZ = baseZ.maxOrNull() ?: 0
        val completeBase = (0 until baseInputCount).map { inputId ->
            suppliedBase[inputId] ?: StudioCompositorLayerLayout(
                inputId = inputId,
                left = -1f, bottom = -1f, right = 1f, top = 1f,
                zIndex = StudioGpuMedia3ZOrder.defaultSourceOverZIndex(inputId)
            )
        }

        val extraLayouts = extraVideoPlan.inputs.map { input ->
            StudioCompositorLayerLayout(
                inputId = input.inputId,
                left = -1f, bottom = -1f, right = 1f, top = 1f,
                opacity = input.opacity,
                zIndex = highestBaseZ + input.zIndex
            )
        }
        val windows = extraVideoPlan.inputs.associate { input ->
            input.inputId to StudioCompositorVisibilityWindow(
                startUs = input.startUs,
                endUs = input.startUs + input.durationUs
            )
        }
        return StudioMultiTrackVideoCompositorPlan(
            layouts = completeBase + extraLayouts,
            visibilityWindowsByInputId = windows,
            errors = emptyList()
        )
    }
}
