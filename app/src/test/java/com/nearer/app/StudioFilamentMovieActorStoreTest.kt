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
        listOf("movie-a", "movie-b").forEach { id ->
            context.getSharedPreferences("nearer_studio_3d_scene_$id", Context.MODE_PRIVATE)
                .edit().clear().commit()
        }
    }

    @Test
    fun keepsEachMovieCharacterRosterAndEditsIndependent() {
        StudioFilamentMovieActorStore.add(context, "content://models/hero.glb", "movie-a")
        StudioFilamentMovieActorStore.add(context, "content://models/dragon.glb", "movie-b")
        StudioFilamentMovieActorStore.updateTransform(context, 0, 1.7f, 35f, 0.2f, "movie-a")
        StudioFilamentMovieActorStore.updateAnimation(context, 0, 2, "movie-a")

        val firstMovie = StudioFilamentMovieActorStore.load(context, "movie-a")
        val secondMovie = StudioFilamentMovieActorStore.load(context, "movie-b")

        assertEquals(listOf("content://models/hero.glb"), firstMovie.map { it.uri })
        assertEquals(1.7f, firstMovie.single().scale, 0.001f)
        assertEquals(2, firstMovie.single().animationIndex)
        assertEquals(listOf("content://models/dragon.glb"), secondMovie.map { it.uri })
        assertEquals(1f, secondMovie.single().scale, 0.001f)
        assertEquals(0, secondMovie.single().animationIndex)
        assertTrue(StudioFilamentMovieActorStore.load(context).isEmpty())
    }

    @Test
    fun storesAppearanceControlsIndependentlyForEachMovie() {
        StudioFilamentMovieActorStore.add(context, "content://models/hero.glb", "movie-a")
        StudioFilamentMovieActorStore.add(context, "content://models/dragon.glb", "movie-b")
        val mask = StudioFilamentActorMask(true, 0.35f, 0.6f, 0.3f, 0.4f, 0.12f)
        StudioFilamentMovieActorStore.updateAppearance(
            context, 0, 0.4f, mask, StudioVisualBlendMode.SCREEN, "movie-a"
        )

        val editedMovie = StudioFilamentMovieActorStore.load(context, "movie-a").single()
        val untouchedMovie = StudioFilamentMovieActorStore.load(context, "movie-b").single()

        assertEquals(0.4f, editedMovie.opacity, 0.001f)
        assertEquals(mask, editedMovie.mask)
        assertEquals(StudioVisualBlendMode.SCREEN, editedMovie.blendMode)
        assertEquals(1f, untouchedMovie.opacity, 0.001f)
        assertEquals(StudioFilamentActorMask(), untouchedMovie.mask)
        assertEquals(StudioVisualBlendMode.NORMAL, untouchedMovie.blendMode)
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

    @Test
    fun storesIndependentAnimationWindowsAndKeepsThemWhenLayersMove() {
        StudioFilamentMovieActorStore.add(context, "content://models/hero.glb")
        StudioFilamentMovieActorStore.add(context, "content://models/dragon.glb")
        StudioFilamentMovieActorStore.updateAnimationWindow(context, 1, 12_000L, 48_000L)

        val reordered = StudioFilamentMovieActorStore.move(context, 1, -1)

        assertEquals("content://models/dragon.glb", reordered.first().uri)
        assertEquals(12_000L, reordered.first().animationStartMs)
        assertEquals(48_000L, reordered.first().animationEndMs)
        assertEquals(0L, reordered.last().animationStartMs)
        assertEquals(1_800_000L, reordered.last().animationEndMs)
        assertEquals(reordered, StudioFilamentMovieActorStore.load(context))
    }

    @Test
    fun persistsIndependentVisibilityWindowsAcrossActorReordering() {
        StudioFilamentMovieActorStore.add(context, "content://models/hero.glb")
        StudioFilamentMovieActorStore.add(context, "content://models/dragon.glb")
        StudioFilamentMovieActorStore.updateVisibilityWindow(context, 1, 0.2f, 0.8f)
        val reordered = StudioFilamentMovieActorStore.move(context, 1, -1)
        assertEquals(0.2f, reordered.first().visibilityStartFraction, 0.001f)
        assertEquals(0.8f, reordered.first().visibilityEndFraction, 0.001f)
        assertEquals(0f, reordered.last().visibilityStartFraction, 0.001f)
        assertEquals(1f, reordered.last().visibilityEndFraction, 0.001f)
        assertEquals(reordered, StudioFilamentMovieActorStore.load(context))
    }

    @Test
    fun rejectsInvalidVisibilityWindows() {
        StudioFilamentMovieActorStore.add(context, "content://models/hero.glb")
        assertTrue(runCatching { StudioFilamentMovieActorStore.updateVisibilityWindow(context, 0, 0.5f, 0.5f) }.isFailure)
        assertTrue(runCatching { StudioFilamentMovieActorStore.updateVisibilityWindow(context, 0, -0.1f, 0.8f) }.isFailure)
        assertTrue(runCatching { StudioFilamentMovieActorStore.updateVisibilityWindow(context, 0, 0.2f, 1.1f) }.isFailure)
    }

    @Test
    fun rejectsEmptyOrOutOfRangeAnimationWindows() {
        StudioFilamentMovieActorStore.add(context, "content://models/hero.glb")
        assertTrue(runCatching {
            StudioFilamentMovieActorStore.updateAnimationWindow(context, 0, 5_000L, 5_000L)
        }.isFailure)
        assertTrue(runCatching {
            StudioFilamentMovieActorStore.updateAnimationWindow(context, 0, 1_799_001L, 1_800_000L)
        }.isFailure)
        assertTrue(runCatching {
            StudioFilamentMovieActorStore.updateAnimationWindow(context, 0, 0L, 0L)
        }.isFailure)
    }

    @Test
    fun persistsIndependentActorAppearanceAcrossReordering() {
        StudioFilamentMovieActorStore.add(context, "content://models/hero.glb")
        StudioFilamentMovieActorStore.add(context, "content://models/dragon.glb")
        val mask = StudioFilamentActorMask(true, 0.3f, 0.6f, 0.25f, 0.4f, 0.1f)
        StudioFilamentMovieActorStore.updateAppearance(context, 1, 0.42f, mask, StudioVisualBlendMode.MULTIPLY)
        val moved = StudioFilamentMovieActorStore.move(context, 1, -1)
        assertEquals(0.42f, moved.first().opacity, 0.001f)
        assertEquals(mask, moved.first().mask)
        assertEquals(StudioVisualBlendMode.MULTIPLY, moved.first().blendMode)
        assertEquals(1f, moved.last().opacity, 0.001f)
        assertEquals(moved, StudioFilamentMovieActorStore.load(context))
    }

    @Test
    fun clampsCorruptAppearanceValuesAndUsesSafeDefaults() {
        StudioFilamentMovieActorStore.add(context, "content://models/hero.glb")
        StudioFilamentMovieActorStore.updateAppearance(
            context, 0, Float.NaN,
            StudioFilamentActorMask(true, Float.NaN, -1f, 0f, 2f, Float.POSITIVE_INFINITY),
            StudioVisualBlendMode.ADD
        )
        val actor = StudioFilamentMovieActorStore.load(context).single()
        assertEquals(1f, actor.opacity, 0.001f)
        assertEquals(0.5f, actor.mask.centerX, 0.001f)
        assertEquals(0f, actor.mask.centerY, 0.001f)
        assertEquals(0.05f, actor.mask.radiusX, 0.001f)
        assertEquals(0.5f, actor.mask.radiusY, 0.001f)
        assertEquals(0.04f, actor.mask.feather, 0.001f)
        assertEquals(StudioVisualBlendMode.ADD, actor.blendMode)
    }

}
