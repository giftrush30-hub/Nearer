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
    fun onlyTheSelectedAvatarChoiceAnimatesInThePicker() {
        assertTrue(nearerAvatarChoiceShouldAnimate(true))
        assertEquals(false, nearerAvatarChoiceShouldAnimate(false))
    }
}
