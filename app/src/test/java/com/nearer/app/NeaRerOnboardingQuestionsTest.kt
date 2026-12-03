package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerOnboardingQuestionsTest {
    @Test
    fun allSixFriendlyQuestionsRemainAvailableInTheAgreedOrder() {
        assertEquals(
            listOf("personality", "reason", "interests", "values", "free_time", "welcome"),
            NeaRerOnboardingQuestions.map { it.id }
        )
        assertEquals(6, NeaRerOnboardingQuestions.size)
    }

    @Test
    fun everyQuestionKeepsItsFullSetOfAnswerChoices() {
        val expected = listOf(
            listOf("Calm", "Adventurous", "Creative", "Funny", "Thoughtful", "A little of everything"),
            listOf("Chat with friends", "Share files", "Meet people", "Join groups", "Play games", "A bit of everything"),
            listOf("Music", "Technology", "Sports", "Art", "Learning", "Movies"),
            listOf("Privacy", "Real friendship", "Creativity", "Community", "Freedom", "Keeping things simple"),
            listOf("Listening to music", "Reading", "Gaming", "Creating things", "Exploring", "Relaxing"),
            listOf("Warm and friendly", "Simple and quiet", "Fun and lively", "Surprise me")
        )
        assertEquals(expected, NeaRerOnboardingQuestions.map { it.options })
    }

    @Test
    fun displayNamePreviewMatchesSavedNameNormalization() {
        assertEquals("A B C", normalizeNeaRerDisplayName("  A|B\nC  "))
        assertEquals("Friendly Name", normalizeNeaRerDisplayName("Friendly   Name"))
    }

    @Test
    fun displayNameIsLimitedToTwentyFourCharacters() {
        assertEquals(24, normalizeNeaRerDisplayName("abcdefghijklmnopqrstuvwxyz012345").length)
    }

    @Test
    fun everyQuestionHasAFriendlyPromptAndEmoji() {
        assertTrue(NeaRerOnboardingQuestions.all { it.prompt.isNotBlank() && it.emoji.isNotBlank() })
    }

    @Test
    fun interestsAllowMoreThanOneChoiceAndCanBeUnselected() {
        val first = updateNeaRerOnboardingSelection("interests", emptySet(), "Music")
        val second = updateNeaRerOnboardingSelection("interests", first, "Art")
        assertEquals(setOf("Music", "Art"), second)
        assertEquals(setOf("Art"), updateNeaRerOnboardingSelection("interests", second, "Music"))
    }

    @Test
    fun otherQuestionsKeepOnlyOneChoiceAtATime() {
        val first = updateNeaRerOnboardingSelection("personality", emptySet(), "Calm")
        assertEquals(setOf("Creative"), updateNeaRerOnboardingSelection("personality", first, "Creative"))
        assertTrue(updateNeaRerOnboardingSelection("personality", first, "Calm").isEmpty())
    }
}
