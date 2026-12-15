package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NeaRerAvatarMotionProfileTest {
    private val avatarIds = listOf(
        "aurora", "spark", "wave", "sun",
        "orbit", "bloom", "leaf", "star"
    )

    @Test
    fun allEightAvatarIdsKeepTheirOwnStablePortraitSlots() {
        assertEquals((0..7).toList(), avatarIds.map(::nearerAvatarPortraitIndex))
        assertEquals(0, nearerAvatarPortraitIndex("unknown-legacy-avatar"))
    }

    @Test
    fun eachAvatarHasAStaggeredMotionPhaseAndDistinctRhythm() {
        val phases = avatarIds.map(::nearerAvatarMotionPhaseMillis)
        val profiles = avatarIds.map(::nearerAvatarMotionProfile)

        assertEquals(8, phases.toSet().size)
        assertEquals(8, profiles.toSet().size)
        assertTrue(profiles.all { it.breathingMillis in 3_600..4_265 })
        assertTrue(profiles.all { it.blinkMillis in 5_000..6_610 })
        assertNotEquals(profiles.first(), profiles.last())
    }

    @Test
    fun olderAndroidVersionsDoNotCallTheUnavailableAnimatorSettingsApi() {
        assertEquals(true, nearerAvatarSystemAnimationsEnabled(24, false))
        assertEquals(true, nearerAvatarSystemAnimationsEnabled(25, false))
    }

    @Test
    fun newerAndroidVersionsRespectTheSystemAnimationSetting() {
        assertEquals(false, nearerAvatarSystemAnimationsEnabled(26, false))
        assertEquals(true, nearerAvatarSystemAnimationsEnabled(35, true))
    }

    @Test
    fun blinkClosesTheEyeFullyAndClampsOutOfRangeProgress() {
        assertEquals(1f, nearerAvatarEyeOpening(0f), 0f)
        assertEquals(0.5f, nearerAvatarEyeOpening(0.5f), 0f)
        assertEquals(0f, nearerAvatarEyeOpening(1f), 0f)
        assertEquals(1f, nearerAvatarEyeOpening(-0.4f), 0f)
        assertEquals(0f, nearerAvatarEyeOpening(1.4f), 0f)
    }

    @Test
    fun shapedEyeContoursCollapseToZeroAtFullBlinkClosure() {
        assertEquals(0f, nearerAvatarEyeContourOffset(0.014f, 1f), 0f)
        assertEquals(0f, nearerAvatarEyeContourOffset(0.010f, 1f), 0f)
        assertEquals(0.007f, nearerAvatarEyeContourOffset(0.014f, 0.5f), 0.000001f)
        assertEquals(0.014f, nearerAvatarEyeContourOffset(0.014f, 0f), 0f)
    }

    @Test
    fun onlyTheSelectedAvatarChoiceAnimatesInThePicker() {
        assertTrue(nearerAvatarChoiceShouldAnimate(true))
        assertEquals(false, nearerAvatarChoiceShouldAnimate(false))
    }
}
