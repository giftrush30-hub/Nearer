package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class NeaRerOnboardingQuestionsTest {
    
    @Test
    fun onlyTheSelectedAvatarChoiceAnimatesInPickers() {
        assertTrue(nearerAvatarChoiceShouldAnimate(isSelected = true))
        assertFalse(nearerAvatarChoiceShouldAnimate(isSelected = false))
    }

    @Test
    fun allEightAvatarIdsResolveToTheirStableAtlasSlots() {
        assertEquals(
            listOf(0, 1, 2, 3, 4, 5, 6, 7),
            listOf("aurora", "spark", "wave", "sun", "orbit", "bloom", "leaf", "star")
                .map(::nearerAvatarPortraitIndex)
        )
    }

    @Test
    fun unknownAvatarIdSafelyUsesTheFirstPortrait() {
        assertEquals(0, nearerAvatarPortraitIndex("unknown-legacy-avatar"))
    }



    @Test
    fun visibleAvatarsReceiveStableStaggeredAnimationPhases() {
        val ids = listOf("aurora", "spark", "wave", "sun", "orbit", "bloom", "leaf", "star")
        val phases = ids.map(::nearerAvatarMotionPhaseMillis)

        assertEquals(listOf(0, 137, 274, 411, 548, 685, 822, 959), phases)
        assertEquals(8, phases.distinct().size)
        assertEquals(0, nearerAvatarMotionPhaseMillis("unknown-legacy-avatar"))
    }

    @Test
    fun everyAvatarHasADistinctCalmMotionRhythm() {
        val ids = listOf("aurora", "spark", "wave", "sun", "orbit", "bloom", "leaf", "star")
        val profiles = ids.map(::nearerAvatarMotionProfile)

        assertEquals(8, profiles.map { it.breathingMillis }.distinct().size)
        assertEquals(8, profiles.map { it.swayMillis }.distinct().size)
        assertEquals(8, profiles.map { it.blinkMillis }.distinct().size)
        assertTrue(profiles.all { it.blinkMillis in 5_000..6_610 })
        assertTrue(profiles.all { it.blinkLeadMillis in 700..880 })
    }

    @Test
    fun unknownAvatarUsesTheSafeDefaultMotionRhythm() {
        assertEquals(nearerAvatarMotionProfile("aurora"), nearerAvatarMotionProfile("old-avatar-id"))
    }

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
    fun backMovesThroughQuestionsBeforeReturningToPreviousStep() {
        assertEquals(NeaRerOnboardingPosition(2, 4), moveNeaRerOnboardingBack(NeaRerOnboardingPosition(2, 5)))
        assertEquals(NeaRerOnboardingPosition(1, 0), moveNeaRerOnboardingBack(NeaRerOnboardingPosition(2, 0)))
        assertEquals(NeaRerOnboardingPosition(0, 0), moveNeaRerOnboardingBack(NeaRerOnboardingPosition(1, 0)))
    }

    @Test
    fun nextAdvancesQuestionsThenMovesToPhotoStep() {
        assertEquals(NeaRerOnboardingPosition(2, 1), moveNeaRerOnboardingNext(NeaRerOnboardingPosition(2, 0), 6))
        assertEquals(NeaRerOnboardingPosition(3, 5), moveNeaRerOnboardingNext(NeaRerOnboardingPosition(2, 5), 6))
        assertEquals(NeaRerOnboardingPosition(4, 0), moveNeaRerOnboardingNext(NeaRerOnboardingPosition(3, 0), 6))
        assertEquals(NeaRerOnboardingPosition(5, 0), moveNeaRerOnboardingNext(NeaRerOnboardingPosition(4, 0), 6))
        assertEquals(NeaRerOnboardingPosition(5, 0), moveNeaRerOnboardingNext(NeaRerOnboardingPosition(5, 0), 6))
    }

    @Test
    fun skipCurrentQuestionAdvancesAndLastSkipMovesToPhotoStep() {
        assertEquals(NeaRerOnboardingPosition(2, 3), skipNeaRerOnboardingQuestion(NeaRerOnboardingPosition(2, 2), 6))
        assertEquals(NeaRerOnboardingPosition(3, 5), skipNeaRerOnboardingQuestion(NeaRerOnboardingPosition(2, 5), 6))
    }

    @Test
    fun skipAllQuestionsMovesDirectlyToPhotoStep() {
        assertEquals(NeaRerOnboardingPosition(3, 2), skipAllNeaRerOnboardingQuestions(NeaRerOnboardingPosition(2, 2)))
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
