package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFilamentActorSelectionPlannerTest {
    private fun actor(index: Int, uri: String) = StudioFilamentStoredActor(index, uri)

    @Test
    fun preservesTheSelectedCharacterWhenAnotherCharacterIsRemoved() {
        val remaining = listOf(actor(0, "hero.glb"), actor(1, "dragon.glb"))

        val result = StudioFilamentActorSelectionPlanner.afterRemoval(
            remainingActors = remaining,
            removedIndex = 2,
            previouslySelectedUri = "dragon.glb"
        )

        assertEquals(1, result.selectedIndex)
        assertEquals("dragon.glb", result.selectedActor?.uri)
        assertFalse(result.selectionChanged)
    }

    @Test
    fun selectsTheNextAvailableCharacterWhenTheSelectedCharacterIsRemoved() {
        val remaining = listOf(actor(0, "hero.glb"), actor(1, "dragon.glb"))

        val result = StudioFilamentActorSelectionPlanner.afterRemoval(
            remainingActors = remaining,
            removedIndex = 1,
            previouslySelectedUri = "phoenix.glb"
        )

        assertEquals(1, result.selectedIndex)
        assertEquals("dragon.glb", result.selectedActor?.uri)
        assertTrue(result.selectionChanged)
    }

    @Test
    fun clampsSelectionToTheLastRemainingCharacterWhenLastActorIsRemoved() {
        val remaining = listOf(actor(0, "hero.glb"))

        val result = StudioFilamentActorSelectionPlanner.afterRemoval(
            remainingActors = remaining,
            removedIndex = 2,
            previouslySelectedUri = "dragon.glb"
        )

        assertEquals(0, result.selectedIndex)
        assertEquals("hero.glb", result.selectedActor?.uri)
        assertTrue(result.selectionChanged)
    }

    @Test
    fun handlesAnEmptySceneWithoutInventingAnActor() {
        val result = StudioFilamentActorSelectionPlanner.afterRemoval(
            remainingActors = emptyList(),
            removedIndex = 0,
            previouslySelectedUri = "hero.glb"
        )

        assertEquals(0, result.selectedIndex)
        assertNull(result.selectedActor)
        assertTrue(result.selectionChanged)
    }
}
