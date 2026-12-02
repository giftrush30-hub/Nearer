package com.nearer.app

import androidx.media3.transformer.Effects
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

@androidx.media3.common.util.UnstableApi
class StudioFilamentMovieCompositionEffectTest {
    private fun scene() = StudioFilamentMovieScene(
        durationMs = 1_000L,
        frameRate = 30,
        actors = listOf(StudioFilamentMovieActor("hero", byteArrayOf(1, 2, 3), zIndex = 10))
    )

    @Test
    fun appendsFilamentEffectWithoutDroppingAudioProcessorList() {
        val original = Effects(emptyList(), emptyList())

        val result = StudioFilamentMovieCompositionEffectApplier.appendEffects(original, scene())

        assertNotSame(original, result)
        assertEquals(original.audioProcessors, result.audioProcessors)
        assertEquals(1, result.videoEffects.size)
        assertTrue(result.videoEffects.single() is StudioFilamentMovieGlEffect)
        assertTrue(original.videoEffects.isEmpty())
    }

    @Test
    fun doesNotMutateOriginalCompositionEffects() {
        val original = Effects(emptyList(), emptyList())
        val originalVideoEffects = original.videoEffects.toList()

        val result = StudioFilamentMovieCompositionEffectApplier.appendEffects(original, scene())

        assertEquals(originalVideoEffects, original.videoEffects)
        assertEquals(1, result.videoEffects.size)
        assertTrue(result.videoEffects.single() is StudioFilamentMovieGlEffect)
    }

    @Test
    fun rejectsAnimationTracksForActorsThatAreNotLoaded() {
        val error = runCatching {
            StudioFilamentMovieScene(
                durationMs = 1_000L,
                frameRate = 30,
                actors = listOf(StudioFilamentMovieActor("hero", byteArrayOf(1), zIndex = 0)),
                animationTracks = listOf(
                    Studio3DAnimationExportTrack("dragon", "Fly", 0L, 1_000L, 500L)
                )
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("not loaded"))
    }

    @Test
    fun capsActorsToSevenBecauseTheEighthLayerIsReservedForVideo() {
        val error = runCatching {
            StudioFilamentMovieScene(
                durationMs = 1_000L,
                frameRate = 30,
                actors = (1..8).map {
                    StudioFilamentMovieActor("actor-$it", byteArrayOf(1), zIndex = it)
                }
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("1..7"))
    }
}
