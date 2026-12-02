package com.nearer.app

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence

@UnstableApi
internal data class StudioCrossfadeMedia3Composition(
    val plan: StudioCrossfadeCompositionPlan,
    val videoSequences: List<EditedMediaItemSequence>,
    val compositorSettings: StudioMedia3VideoCompositorSettings
)

/** Builds one video-only Media3 sequence per clip, with explicit leading gaps for overlap timing. */
@UnstableApi
internal object StudioCrossfadeMedia3SequenceBuilder {
    fun build(
        items: List<EditedMediaItem>,
        clipDurationsMs: List<Long>,
        transitionDurationMs: Int,
        replacementBackgroundLayout: StudioReplacementBackgroundLayout? = null,
        frameRate: Int = 30
    ): StudioCrossfadeMedia3Composition {
        require(items.isNotEmpty() && items.size == clipDurationsMs.size) {
            "Every crossfade clip must have one matching edited media item and duration."
        }
        val plan = StudioCrossfadeCompositionPlanner.plan(
            clipDurationsMs = clipDurationsMs,
            requestedOverlapMs = transitionDurationMs,
            frameRate = frameRate,
            enabled = true
        )
        require(plan.isValid) { plan.errors.joinToString(" ") }

        val sequences = plan.clips.map { window ->
            val builder = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_VIDEO))
            if (window.startUs > 0L) builder.addGap(window.startUs)
            builder.addItem(items[window.inputId])
            builder.build()
        }

        val layouts = if (replacementBackgroundLayout != null) {
            val base = StudioReplacementBackgroundLayoutPlanner.layouts(replacementBackgroundLayout)
            val foreground = base.first()
            val background = base.last().copy(inputId = items.size, zIndex = 0)
            plan.clips.map { window ->
                foreground.copy(inputId = window.inputId, zIndex = items.size - window.inputId)
            } + background
        } else {
            plan.clips.map { window ->
                StudioCompositorLayerLayout(
                    inputId = window.inputId,
                    left = -1f, bottom = -1f, right = 1f, top = 1f,
                    zIndex = items.size - window.inputId
                )
            }
        }
        return StudioCrossfadeMedia3Composition(
            plan = plan,
            videoSequences = sequences,
            compositorSettings = StudioMedia3VideoCompositorSettings(
                layouts = layouts,
                crossfadeTransitions = plan.transitions
            )
        )
    }
}
