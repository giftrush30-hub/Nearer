package com.nearer.app

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.VideoCompositorSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@androidx.media3.common.util.UnstableApi
@OptIn(androidx.media3.common.util.ExperimentalApi::class)
class StudioFilamentMovieCompositionEffectTest {
    private fun scene() = StudioFilamentMovieScene(
        durationMs = 1_000L,
        frameRate = 30,
        actors = listOf(StudioFilamentMovieActor("hero", byteArrayOf(1, 2, 3), zIndex = 10))
    )

    @Test
    fun adds3dEffectAfterCompositionWithoutDroppingSequencesOrAudio() {
        val video = EditedMediaItemSequence.withVideoFrom(
            listOf(EditedMediaItem.Builder(MediaItem.fromUri("file:///video.mp4")).build())
        )
        val audio = EditedMediaItemSequence.withAudioFrom(
            listOf(EditedMediaItem.Builder(MediaItem.fromUri("file:///audio.m4a")).build())
        )
        val settings = VideoCompositorSettings.DEFAULT
        val original = Composition.Builder(listOf(video, audio))
            .setVideoCompositorSettings(settings)
            .setTransmuxAudio(true)
            .build()

        val result = StudioFilamentMovieCompositionEffectApplier.apply(original, scene())

        assertEquals(2, result.sequences.size)
        assertEquals(setOf(C.TRACK_TYPE_VIDEO), result.sequences[0].trackTypes)
        assertEquals(setOf(C.TRACK_TYPE_AUDIO), result.sequences[1].trackTypes)
        assertSame(settings, result.videoCompositorSettings)
        assertTrue(result.transmuxAudio)
        assertFalse(result.transmuxVideo)
        assertTrue(result.effects.videoEffects.last() is StudioFilamentMovieGlEffect)
        assertEquals(original.effects.audioProcessors, result.effects.audioProcessors)
    }

    @Test
    fun doesNotMutateTheOriginalCompositionEffects() {
        val sequence = EditedMediaItemSequence.withVideoFrom(
            listOf(EditedMediaItem.Builder(MediaItem.fromUri("file:///video.mp4")).build())
        )
        val original = Composition.Builder(listOf(sequence)).build()
        val originalVideoEffects = original.effects.videoEffects

        val result = StudioFilamentMovieCompositionEffectApplier.apply(original, scene())

        assertEquals(originalVideoEffects, original.effects.videoEffects)
        assertEquals(1, result.effects.videoEffects.size)
        assertTrue(result.effects.videoEffects.single() is StudioFilamentMovieGlEffect)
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
