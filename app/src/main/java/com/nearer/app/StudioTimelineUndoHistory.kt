package com.nearer.app

/**
 * One recoverable editor snapshot. It covers the movie timeline and its dependent layers,
 * so undoing a clip move/split cannot leave captions or animated shape-warp keys attached
 * to the wrong clip. All collections are immutable snapshots, never Compose state lists.
 */
internal data class StudioTimelineUndoSnapshot(
    val clips: List<StudioVideoClipState>,
    val backgroundAudioUri: String?,
    val backgroundAudioName: String,
    val musicMuted: Boolean,
    val videoTrackLocked: Boolean,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val chromaKeyEnabled: Boolean,
    val chromaKeyColor: Int,
    val chromaTolerance: Float,
    val chromaSoftness: Float,
    val chromaDespill: Float,
    val replacementBackgroundUri: String?,
    val backgroundLayout: StudioReplacementBackgroundLayout,
    val manualMaskEnabled: Boolean,
    val maskCenterX: Float,
    val maskCenterY: Float,
    val maskRadiusX: Float,
    val maskRadiusY: Float,
    val maskFeather: Float,
    val subjectScale: Float,
    val subjectRotation: Float,
    val meshWarpEnabled: Boolean,
    val meshWarpPins: List<StudioMeshWarpPin>,
    val meshWarpKeyframes: Map<Int, List<StudioMeshWarpKeyframe>>,
    val photoMotionEnabled: Boolean,
    val textOverlay: StudioVideoTextOverlay,
    val captionLayers: List<StudioVideoCaptionLayer>,
    val transitionStyle: StudioVideoTransitionStyle,
    val transitionDurationMs: Int,
    val selectedParticlePreset: StudioParticlePreset?,
    val movieVocalProfile: StudioVocalProfile?,
    val exportQuality: StudioExportQuality,
    /** Includes independent movie audio lanes so their edits participate in undo/redo. */
    val multiTrackProject: StudioMultiTrackProject? = null
)

/**
 * Bounded, in-memory undo/redo history for one open timeline.
 *
 * The editor persists every restored state through its existing autosave/preferences pipeline.
 * Recording is explicit and equality-aware; a new edit after undo invalidates the redo branch.
 */
internal class StudioTimelineUndoHistory<T>(private val maxEntries: Int = 40) {
    private val undoEntries = mutableListOf<T>()
    private val redoEntries = mutableListOf<T>()

    init {
        require(maxEntries in 1..200) { "Timeline history must retain between 1 and 200 snapshots." }
    }

    val canUndo: Boolean get() = undoEntries.isNotEmpty()
    val canRedo: Boolean get() = redoEntries.isNotEmpty()
    val undoCount: Int get() = undoEntries.size
    val redoCount: Int get() = redoEntries.size

    fun record(before: T, after: T) {
        if (before == after) return
        undoEntries += before
        if (undoEntries.size > maxEntries) undoEntries.removeAt(0)
        redoEntries.clear()
    }

    fun undo(current: T): T? {
        if (undoEntries.isEmpty()) return null
        redoEntries += current
        if (redoEntries.size > maxEntries) redoEntries.removeAt(0)
        return undoEntries.removeAt(undoEntries.lastIndex)
    }

    fun redo(current: T): T? {
        if (redoEntries.isEmpty()) return null
        undoEntries += current
        if (undoEntries.size > maxEntries) undoEntries.removeAt(0)
        return redoEntries.removeAt(redoEntries.lastIndex)
    }

    fun clear() {
        undoEntries.clear()
        redoEntries.clear()
    }
}
