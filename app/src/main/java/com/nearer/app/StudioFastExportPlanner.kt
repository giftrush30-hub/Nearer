package com.nearer.app

/** Conservative gate for the zero-reencode export path. */
internal data class StudioFastExportConditions(
    val clipCount: Int,
    val isFullLength: Boolean,
    val sourceMimeType: String?,
    val hasVisualEdits: Boolean,
    val hasCaptions: Boolean,
    val hasParticleEffects: Boolean,
    val hasMusic: Boolean,
    val hasReplacementBackground: Boolean,
    val hasTransition: Boolean,
    /** Any active independent audio lane must be rendered into the finished movie. */
    val hasAdditionalAudio: Boolean = false,
    /** Clip fades or vocal processing alter source audio and require rendering. */
    val hasClipAudioProcessing: Boolean = false,
    /** A Filament scene is a visual layer and cannot be preserved by copying the source file. */
    val has3DScene: Boolean = false
)

internal object StudioFastExportPlanner {
    fun canCopyOriginal(conditions: StudioFastExportConditions): Boolean =
        conditions.clipCount == 1 &&
            conditions.isFullLength &&
            conditions.sourceMimeType.equals("video/mp4", ignoreCase = true) &&
            !conditions.hasVisualEdits &&
            !conditions.hasCaptions &&
            !conditions.hasParticleEffects &&
            !conditions.hasMusic &&
            !conditions.hasReplacementBackground &&
            !conditions.hasTransition &&
            !conditions.hasAdditionalAudio &&
            !conditions.hasClipAudioProcessing &&
            !conditions.has3DScene
}
