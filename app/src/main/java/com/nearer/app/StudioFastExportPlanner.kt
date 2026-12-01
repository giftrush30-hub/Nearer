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
    val hasTransition: Boolean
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
            !conditions.hasTransition
}
