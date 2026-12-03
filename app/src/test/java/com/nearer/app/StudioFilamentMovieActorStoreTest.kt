package com.nearer.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StudioFilamentMovieActorStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun clearScenePreferences() {
        context.getSharedPreferences("nearer_studio_3d_scene", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun migratesTheOriginalSingleCharacterWithoutLosingItsSettings() {
        context.getSharedPreferences("nearer_studio_3d_scene", Context.MODE_PRIVATE)
            .edit()
            .putString("model_uri", "content://models/hero.glb")
            .putFloat("scale", 1.8f)
            .putFloat("rotation_y", 45f)
            .putFloat("height", 0.25f)
            .putInt("animation_index", 2)
            .commit()

        val actors = StudioFilamentMovieActorStore.load(context)

        assertEquals(1, actors.size)
        assertEquals("content://models/hero.glb", actors.single().uri)
        assertEquals(1.8f, actors.single().scale, 0.001f)
        assertEquals(45f, actors.single().rotationYDegrees, 0.001f)
        assertEquals(0.25f, actors.single().verticalOffset, 0.001f)
        assertEquals(2, actors.single().animationIndex)
    }

    @Test
    fun storesIndependentActorTransformsAnimationsAndLayerOrder() {
        StudioFilamentMovieActorStore.add(context, "content://models/hero.glb")
        StudioFilamentMovieActorStore.add(context, "content://models/dragon.glb")
        StudioFilamentMovieActorStore.updateTransform(context, 1, 2f, 90f, -0.2f)
        StudioFilamentMovieActorStore.updateAnimation(context, 1, 3)

        val reordered = StudioFilamentMovieActorStore.move(context, 1, -1)

        assertEquals(listOf("content://models/dragon.glb", "content://models/hero.glb"), reordered.map { it.uri })
        assertEquals(2f, reordered.first().scale, 0.001f)
        assertEquals(90f, reordered.first().rotationYDegrees, 0.001f)
        assertEquals(-0.2f, reordered.first().verticalOffset, 0.001f)
        assertEquals(3, reordered.first().animationIndex)
        assertEquals(listOf("studio-model-0", "studio-model-1"), reordered.map { it.actorId })
    }

    @Test
    fun removesActorAndCompactsThePersistedRoster() {
        StudioFilamentMovieActorStore.add(context, "content://models/one.glb")
        StudioFilamentMovieActorStore.add(context, "content://models/two.glb")
        StudioFilamentMovieActorStore.add(context, "content://models/three.glb")

        val remaining = StudioFilamentMovieActorStore.remove(context, 1)

        assertEquals(listOf("content://models/one.glb", "content://models/three.glb"), remaining.map { it.uri })
        assertEquals(listOf(0, 1), remaining.map { it.index })
        assertEquals(remaining, StudioFilamentMovieActorStore.load(context))
    }

    @Test
    fun persistsIndependentCharacterMovieInAndOutPointsAcrossReordering() {
        StudioFilamentMovieActorStore.add(context, "content://models/hero.glb")
        StudioFilamentMovieActorStore.add(context, "content://models/dragon.glb")
        StudioFilamentMovieActorStore.updateTimelineWindow(context, 1, 0.25f, 0.75f)

        val reordered = StudioFilamentMovieActorStore.move(context, 1, -1)

        assertEquals(0.25f, reordered.first().timelineStartFraction, 0.001f)
        assertEquals(0.75f, reordered.first().timelineEndFraction, 0.001f)
        assertEquals(0f, reordered.last().timelineStartFraction, 0.001f)
        assertEquals(1f, reordered.last().timelineEndFraction, 0.001f)
        assertEquals(reordered, StudioFilamentMovieActorStore.load(context))
    }

    @Test
    fun clampsInvalidTimelineValuesToAValidPositiveWindow() {
        StudioFilamentMovieActorStore.add(context, "content://models/hero.glb")
        StudioFilamentMovieActorStore.updateTimelineWindow(context, 0, Float.NaN, Float.POSITIVE_INFINITY)
        val actor = StudioFilamentMovieActorStore.load(context).single()
        assertEquals(0f, actor.timelineStartFraction, 0.001f)
        assertEquals(1f, actor.timelineEndFraction, 0.001f)

        StudioFilamentMovieActorStore.updateTimelineWindow(context, 0, 0.95f, 0.2f)
        val adjusted = StudioFilamentMovieActorStore.load(context).single()
        assertEquals(0.95f, adjusted.timelineStartFraction, 0.001f)
        assertEquals(0.96f, adjusted.timelineEndFraction, 0.001f)
    }

    @Test
    fun rejectsDuplicateModelsAndMoreThanSevenActors() {
        StudioFilamentMovieActorStore.add(context, "content://models/one.glb")
        val duplicate = runCatching {
            StudioFilamentMovieActorStore.add(context, "content://models/one.glb")
        }.exceptionOrNull()
        assertTrue(duplicate is IllegalArgumentException)

        repeat(StudioFilamentMovieActorStore.MAX_ACTORS - 1) { index ->
            StudioFilamentMovieActorStore.add(context, "content://models/actor-$index.glb")
        }
        val overflow = runCatching {
            StudioFilamentMovieActorStore.add(context, "content://models/eighth.glb")
        }.exceptionOrNull()
        assertTrue(overflow is IllegalArgumentException)
        assertEquals(7, StudioFilamentMovieActorStore.load(context).size)
    }
}
