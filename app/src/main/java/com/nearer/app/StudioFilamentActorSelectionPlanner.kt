package com.nearer.app

/** Deterministic selection recovery after a character is removed from the local scene roster. */
internal data class StudioFilamentActorSelectionResult(
    val selectedIndex: Int,
    val selectedActor: StudioFilamentStoredActor?,
    val selectionChanged: Boolean
)

internal object StudioFilamentActorSelectionPlanner {
    fun afterRemoval(
        remainingActors: List<StudioFilamentStoredActor>,
        removedIndex: Int,
        previouslySelectedUri: String?
    ): StudioFilamentActorSelectionResult {
        val preservedIndex = remainingActors.indexOfFirst { it.uri == previouslySelectedUri }
        val selectionChanged = preservedIndex < 0
        val selectedIndex = if (selectionChanged) {
            removedIndex.coerceAtLeast(0).coerceAtMost((remainingActors.lastIndex).coerceAtLeast(0))
        } else {
            preservedIndex
        }
        return StudioFilamentActorSelectionResult(
            selectedIndex = selectedIndex,
            selectedActor = remainingActors.getOrNull(selectedIndex),
            selectionChanged = selectionChanged
        )
    }
}
