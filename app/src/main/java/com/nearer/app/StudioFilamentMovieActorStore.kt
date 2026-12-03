package com.nearer.app

import android.content.Context

/** Phone-local actor roster shared by the 3D preview, movie preview and final export. */
internal data class StudioFilamentStoredActor(
    val index: Int,
    val uri: String,
    val scale: Float = 1f,
    val rotationYDegrees: Float = 0f,
    val verticalOffset: Float = 0f,
    val animationIndex: Int = 0,
    val animationStartMs: Long = 0L,
    val animationEndMs: Long = 1_800_000L,
    /** Movie visibility window, separate from the embedded animation playback window. */
    val visibilityStartFraction: Float = 0f,
    val visibilityEndFraction: Float = 1f
) {
    val actorId: String get() = "studio-model-$index"
}

internal object StudioFilamentMovieActorStore {
    private const val PREFERENCES = "nearer_studio_3d_scene"
    private const val COUNT = "actor_count"
    const val MAX_ACTORS = 7

    fun load(context: Context): List<StudioFilamentStoredActor> {
        val prefs = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val count = prefs.getInt(COUNT, 0).coerceIn(0, MAX_ACTORS)
        if (count == 0) {
            // Migrate the original single-model preference without losing its transform/animation.
            val legacyUri = prefs.getString("model_uri", null) ?: return emptyList()
            return listOf(
                StudioFilamentStoredActor(
                    index = 0,
                    uri = legacyUri,
                    scale = prefs.getFloat("scale", 1f).coerceIn(0.1f, 4f),
                    rotationYDegrees = prefs.getFloat("rotation_y", 0f).coerceIn(-360f, 360f),
                    verticalOffset = prefs.getFloat("height", 0f).coerceIn(-1f, 1f),
                    animationIndex = prefs.getInt("animation_index", 0).coerceAtLeast(0)
                )
            )
        }
        return (0 until count).mapNotNull { index ->
            val prefix = "actor_$index"
            prefs.getString("${prefix}_uri", null)?.let { uri ->
                val visibilityStart = prefs.getFloat("${prefix}_visibility_start", 0f)
                    .safeFraction(0f, 0f, 0.99f)
                val visibilityEnd = prefs.getFloat("${prefix}_visibility_end", 1f)
                    .safeFraction(1f, visibilityStart + 0.01f, 1f)
                StudioFilamentStoredActor(
                    index = index,
                    uri = uri,
                    scale = prefs.getFloat("${prefix}_scale", 1f).coerceIn(0.1f, 4f),
                    rotationYDegrees = prefs.getFloat("${prefix}_rotation_y", 0f).coerceIn(-360f, 360f),
                    verticalOffset = prefs.getFloat("${prefix}_height", 0f).coerceIn(-1f, 1f),
                    animationIndex = prefs.getInt("${prefix}_animation_index", 0).coerceAtLeast(0),
                    visibilityStartFraction = visibilityStart,
                    visibilityEndFraction = visibilityEnd,
                    animationStartMs = prefs.getLong("${prefix}_animation_start_ms", 0L).coerceIn(0L, 1_800_000L),
                    animationEndMs = prefs.getLong("${prefix}_animation_end_ms", 1_800_000L).coerceIn(1_000L, 1_800_000L)
                )
            }
        }.mapIndexed { newIndex, actor -> actor.copy(index = newIndex) }
    }

    fun add(context: Context, uri: String): List<StudioFilamentStoredActor> {
        require(uri.isNotBlank()) { "Choose a valid local GLB model." }
        val current = load(context)
        require(current.size < MAX_ACTORS) { "A movie can contain up to seven 3D characters." }
        require(current.none { it.uri == uri }) { "That character is already in this scene." }
        return persist(context, current + StudioFilamentStoredActor(current.size, uri))
    }

    fun replace(context: Context, index: Int, uri: String): List<StudioFilamentStoredActor> {
        require(uri.isNotBlank()) { "Choose a valid local GLB model." }
        val current = load(context)
        require(index in current.indices)
        require(current.none { it.index != index && it.uri == uri }) { "That character is already in this scene." }
        return persist(context, current.map { if (it.index == index) it.copy(uri = uri, animationIndex = 0) else it })
    }

    fun updateTransform(
        context: Context,
        index: Int,
        scale: Float,
        rotationYDegrees: Float,
        verticalOffset: Float
    ) {
        val current = load(context)
        if (index !in current.indices) return
        persist(context, current.map {
            if (it.index == index) it.copy(
                scale = scale.coerceIn(0.1f, 4f),
                rotationYDegrees = rotationYDegrees.coerceIn(-360f, 360f),
                verticalOffset = verticalOffset.coerceIn(-1f, 1f)
            ) else it
        })
    }

    fun updateAnimation(context: Context, index: Int, animationIndex: Int) {
        val current = load(context)
        if (index !in current.indices) return
        persist(context, current.map {
            if (it.index == index) it.copy(animationIndex = animationIndex.coerceAtLeast(0)) else it
        })
    }


    fun updateVisibilityWindow(context: Context, index: Int, startFraction: Float, endFraction: Float) {
        require(startFraction.isFinite() && endFraction.isFinite() &&
            startFraction in 0f..0.99f && endFraction in 0.01f..1f && endFraction > startFraction) {
            "Character visibility must be a positive portion of the movie timeline."
        }
        val current = load(context)
        if (index !in current.indices) return
        persist(context, current.map { actor ->
            if (actor.index == index) actor.copy(
                visibilityStartFraction = startFraction,
                visibilityEndFraction = endFraction
            ) else actor
        })
    }

    private fun Float.safeFraction(fallback: Float, minimum: Float, maximum: Float): Float =
        if (isFinite()) coerceIn(minimum, maximum) else fallback

    fun updateAnimationWindow(context: Context, index: Int, startMs: Long, endMs: Long) {
        require(startMs in 0L..1_799_000L) { "Animation start must be within the 30-minute Studio timeline." }
        require(endMs in 1_000L..1_800_000L && endMs > startMs) {
            "Animation end must be after its start and within the 30-minute Studio timeline."
        }
        val current = load(context)
        if (index !in current.indices) return
        persist(context, current.map {
            if (it.index == index) it.copy(animationStartMs = startMs, animationEndMs = endMs) else it
        })
    }

    fun remove(context: Context, index: Int): List<StudioFilamentStoredActor> {
        val current = load(context)
        require(index in current.indices)
        return persist(context, current.filterNot { it.index == index })
    }

    fun move(context: Context, index: Int, direction: Int): List<StudioFilamentStoredActor> {
        require(direction == -1 || direction == 1)
        val current = load(context).toMutableList()
        require(index in current.indices)
        val target = index + direction
        if (target !in current.indices) return current
        val selected = current[index]
        current[index] = current[target]
        current[target] = selected
        return persist(context, current)
    }

    private fun persist(
        context: Context,
        actors: List<StudioFilamentStoredActor>
    ): List<StudioFilamentStoredActor> {
        require(actors.size <= MAX_ACTORS)
        val prefs = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val editor = prefs.edit().putInt(COUNT, actors.size)
        val oldCount = prefs.getInt(COUNT, 0).coerceIn(0, MAX_ACTORS)
        repeat(oldCount.coerceAtLeast(actors.size)) { index ->
            val prefix = "actor_$index"
            editor.remove("${prefix}_uri")
                .remove("${prefix}_scale")
                .remove("${prefix}_rotation_y")
                .remove("${prefix}_height")
                .remove("${prefix}_animation_index")
                .remove("${prefix}_animation_start_ms")
                .remove("${prefix}_animation_end_ms")
                .remove("${prefix}_visibility_start")
                .remove("${prefix}_visibility_end")
        }
        val normalized = actors.mapIndexed { index, actor -> actor.copy(index = index) }
        normalized.forEach { actor ->
            val prefix = "actor_${actor.index}"
            editor.putString("${prefix}_uri", actor.uri)
                .putFloat("${prefix}_scale", actor.scale)
                .putFloat("${prefix}_rotation_y", actor.rotationYDegrees)
                .putFloat("${prefix}_height", actor.verticalOffset)
                .putInt("${prefix}_animation_index", actor.animationIndex)
                .putLong("${prefix}_animation_start_ms", actor.animationStartMs)
                .putLong("${prefix}_animation_end_ms", actor.animationEndMs)
                .putFloat("${prefix}_visibility_start", actor.visibilityStartFraction.safeFraction(0f, 0f, 0.99f))
                .putFloat("${prefix}_visibility_end", actor.visibilityEndFraction.safeFraction(1f, 0.01f, 1f))
        }
        if (normalized.isEmpty()) {
            editor.remove("model_uri").remove("animation_index")
        } else {
            editor.putString("model_uri", normalized.first().uri)
                .putInt("animation_index", normalized.first().animationIndex)
                .putFloat("scale", normalized.first().scale)
                .putFloat("rotation_y", normalized.first().rotationYDegrees)
                .putFloat("height", normalized.first().verticalOffset)
        }
        editor.apply()
        return normalized
    }
}
