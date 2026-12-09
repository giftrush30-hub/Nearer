package com.nearer.app

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence

/**
 * Concrete Media3 adapter for saved secondary picture rows.
 *
 * Each saved clip becomes one video-only sequence with a leading timeline gap,
 * source trim and playback speed. The compositor settings keep that input
 * transparent outside its own timeline window. Audio is removed here because
 * the offline PCM/AAC renderer owns all movie audio mixing.
 *
 * The editor must add the returned sequences before audio-only sequences and
 * install the returned compositor settings in both preview and final export.
 */
@UnstableApi
internal data class StudioMultiTrackVideoSequenceAssembly(
    val plan: StudioVideoSequencePlan,
    val compositorPlan: StudioMultiTrackVideoCompositorPlan,
    val sequences: List<EditedMediaItemSequence>,
    val compositorSettings: StudioMedia3VideoCompositorSettings
) {
    val isValid: Boolean get() = plan.isValid && compositorPlan.isValid
    val errors: List<String> get() = (plan.errors + compositorPlan.errors).distinct()
}

@UnstableApi
internal object StudioMultiTrackVideoSequenceAssembler {
    fun build(
        project: StudioMultiTrackProject,
        baseInputCount: Int,
        baseLayouts: List<StudioCompositorLayerLayout>,
        crossfadeTransitions: List<StudioCrossfadeTransitionWindow> = emptyList(),
        speedProviderForSpeed: (Float) -> SpeedProvider
    ): StudioMultiTrackVideoSequenceAssembly {
        val lanePlan = StudioMultiTrackVideoLanePlanner.build(project)
        val sequencePlan = StudioMultiTrackVideoSequencePlanner.build(
            lanePlan = lanePlan,
            firstInputId = baseInputCount,
            existingInputCount = baseInputCount
        )
        val compositorPlan = StudioMultiTrackVideoCompositorPlanner.build(
            baseInputCount = baseInputCount,
            baseLayouts = baseLayouts,
            extraVideoPlan = sequencePlan
        )
        if (!sequencePlan.isValid || !compositorPlan.isValid) {
            return StudioMultiTrackVideoSequenceAssembly(
                plan = sequencePlan,
                compositorPlan = compositorPlan,
                sequences = emptyList(),
                compositorSettings = StudioMedia3VideoCompositorSettings(
                    layouts = baseLayouts.ifEmpty {
                        (0 until baseInputCount.coerceAtLeast(1)).map { inputId ->
                            StudioCompositorLayerLayout(inputId, -1f, -1f, 1f, 1f)
                        }
                    },
                    crossfadeTransitions = crossfadeTransitions
                )
            )
        }

        val sequences = sequencePlan.inputs.map { input ->
            val mediaItem = MediaItem.Builder()
                .setUri(Uri.parse(input.sourceUri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(input.sourceInUs / 1_000L)
                        .setEndPositionMs(input.sourceOutUs / 1_000L)
                        .build()
                )
                .build()
            val editedBuilder = EditedMediaItem.Builder(mediaItem)
                .setRemoveAudio(true)
                .setDurationUs(input.sourceOutUs - input.sourceInUs)
            if (input.playbackSpeed != 1f) {
                editedBuilder
                    .setSpeed(speedProviderForSpeed(input.playbackSpeed))
                    .setFrameRate(60)
            }
            val sequence = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_VIDEO))
            if (input.startUs > 0L) sequence.addGap(input.startUs)
            sequence.addItem(editedBuilder.build())
            sequence.build()
        }

        return StudioMultiTrackVideoSequenceAssembly(
            plan = sequencePlan,
            compositorPlan = compositorPlan,
            sequences = sequences,
            compositorSettings = StudioMedia3VideoCompositorSettings(
                layouts = compositorPlan.layouts,
                crossfadeTransitions = crossfadeTransitions,
                visibilityWindowsByInputId = compositorPlan.visibilityWindowsByInputId
            )
        )
    }
}
