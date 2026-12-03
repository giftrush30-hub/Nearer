package com.nearer.app

import android.content.Context

internal data class StudioFilamentActorMask(val enabled:Boolean=false, val centerX:Float=0.5f, val centerY:Float=0.5f, val radiusX:Float=0.48f, val radiusY:Float=0.48f, val feather:Float=0.04f)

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
    val visibilityEndFraction: Float = 1f,
    val opacity: Float = 1f,
    val mask: StudioFilamentActorMask = StudioFilamentActorMask(),
    val blendMode: StudioVisualBlendMode = StudioVisualBlendMode.NORMAL
) {
    val actorId: String get() = "studio-model-$index"
}

internal object StudioFilamentMovieActorStore {
    private const val LEGACY_PREFERENCES = "nearer_studio_3d_scene"
    private fun preferences(context: Context, projectId: String) = context.getSharedPreferences(if (projectId == "workspace") LEGACY_PREFERENCES else "${LEGACY_PREFERENCES}_project_$projectId", Context.MODE_PRIVATE)
    private const val COUNT = "actor_count"
    const val MAX_ACTORS = 7

    fun load(context: Context, projectId: String = "workspace"): List<StudioFilamentStoredActor> {
        val prefs = preferences(context, projectId)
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
                    animationIndex = prefs.getInt("animation_index", 0).coerceAtLeast(0),
                    opacity = 1f, mask = StudioFilamentActorMask(), blendMode = StudioVisualBlendMode.NORMAL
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
                    animationEndMs = prefs.getLong("${prefix}_animation_end_ms", 1_800_000L).coerceIn(1_000L, 1_800_000L),
                    opacity = prefs.getFloat(prefix + "_opacity", 1f).safeFraction(1f, 0f, 1f),
                    mask = StudioFilamentActorMask(
                        enabled = prefs.getBoolean(prefix + "_mask_enabled", false),
                        centerX = prefs.getFloat(prefix + "_mask_center_x", 0.5f).safeFraction(0.5f, 0f, 1f),
                        centerY = prefs.getFloat(prefix + "_mask_center_y", 0.5f).safeFraction(0.5f, 0f, 1f),
                        radiusX = prefs.getFloat(prefix + "_mask_radius_x", 0.48f).safeFraction(0.48f, 0.05f, 0.5f),
                        radiusY = prefs.getFloat(prefix + "_mask_radius_y", 0.48f).safeFraction(0.48f, 0.05f, 0.5f),
                        feather = prefs.getFloat(prefix + "_mask_feather", 0.04f).safeFraction(0.04f, 0f, 0.25f)
                    ),
                    blendMode = prefs.getString(prefix + "_blend_mode", StudioVisualBlendMode.NORMAL.name)
                        ?.let { saved -> StudioVisualBlendMode.values().firstOrNull { it.name == saved } } ?: StudioVisualBlendMode.NORMAL
                )
            }
        }.mapIndexed { newIndex, actor -> actor.copy(index = newIndex) }
    }

    fun add(context: Context, uri: String, projectId: String = "workspace"): List<StudioFilamentStoredActor> {
        require(uri.isNotBlank()) { "Choose a valid local GLB model." }
        val current = load(context, projectId)
        require(current.size < MAX_ACTORS) { "A movie can contain up to seven 3D characters." }
        require(current.none { it.uri == uri }) { "That character is already in this scene." }
        return persist(context, current + StudioFilamentStoredActor(current.size, uri), projectId)
    }

    fun replace(context: Context, index: Int, uri: String, projectId: String = "workspace"): List<StudioFilamentStoredActor> {
        require(uri.isNotBlank()) { "Choose a valid local GLB model." }
        val current = load(context, projectId)
        require(index in current.indices)
        require(current.none { it.index != index && it.uri == uri }) { "That character is already in this scene." }
        return persist(context, current.map { if (it.index == index) it.copy(uri = uri, animationIndex = 0) else it }, projectId)
    }

    fun updateTransform(
        context: Context,
        index: Int,
        scale: Float,
        rotationYDegrees: Float,
        verticalOffset: Float,
        projectId: String = "workspace"
    ) {
        val current = load(context, projectId)
        if (index !in current.indices) return
        persist(context, current.map {
            if (it.index == index) it.copy(
                scale = scale.coerceIn(0.1f, 4f),
                rotationYDegrees = rotationYDegrees.coerceIn(-360f, 360f),
                verticalOffset = verticalOffset.coerceIn(-1f, 1f)
            ) else it
        }, projectId)
    }

    fun updateAnimation(context: Context, index: Int, animationIndex: Int, projectId: String = "workspace") {
        val current = load(context, projectId)
        if (index !in current.indices) return
        persist(context, current.map {
            if (it.index == index) it.copy(animationIndex = animationIndex.coerceAtLeast(0)) else it
        }, projectId)
    }


    fun updateVisibilityWindow(context: Context, index: Int, startFraction: Float, endFraction: Float, projectId: String = "workspace") {
        require(startFraction.isFinite() && endFraction.isFinite() &&
            startFraction in 0f..0.99f && endFraction in 0.01f..1f && endFraction > startFraction) {
            "Character visibility must be a positive portion of the movie timeline."
        }
        val current = load(context, projectId)
        if (index !in current.indices) return
        persist(context, current.map { actor ->
            if (actor.index == index) actor.copy(
                visibilityStartFraction = startFraction,
                visibilityEndFraction = endFraction
            ) else actor
        }, projectId)
    }

    fun updateAppearance(context: Context, index: Int, opacity: Float, mask: StudioFilamentActorMask, blendMode: StudioVisualBlendMode, projectId: String = "workspace") {
        val current = load(context, projectId)
        if (index !in current.indices) return
        val safeMask = mask.copy(
            centerX = mask.centerX.safeFraction(0.5f, 0f, 1f), centerY = mask.centerY.safeFraction(0.5f, 0f, 1f),
            radiusX = mask.radiusX.safeFraction(0.48f, 0.05f, 0.5f), radiusY = mask.radiusY.safeFraction(0.48f, 0.05f, 0.5f),
            feather = mask.feather.safeFraction(0.04f, 0f, 0.25f)
        )
        persist(context, current.map { a -> if (a.index == index) a.copy(opacity=opacity.safeFraction(1f,0f,1f), mask=safeMask, blendMode=blendMode) else a }, projectId)
    }

    private fun Float.safeFraction(fallback: Float, minimum: Float, maximum: Float): Float =
        if (isFinite()) coerceIn(minimum, maximum) else fallback

    fun updateAnimationWindow(context: Context, index: Int, startMs: Long, endMs: Long, projectId: String = "workspace") {
        require(startMs in 0L..1_799_000L) { "Animation start must be within the 30-minute Studio timeline." }
        require(endMs in 1_000L..1_800_000L && endMs > startMs) {
            "Animation end must be after its start and within the 30-minute Studio timeline."
        }
        val current = load(context, projectId)
        if (index !in current.indices) return
        persist(context, current.map {
            if (it.index == index) it.copy(animationStartMs = startMs, animationEndMs = endMs) else it
        }, projectId)
    }

    fun remove(context: Context, index: Int, projectId: String = "workspace"): List<StudioFilamentStoredActor> {
        val current = load(context, projectId)
        require(index in current.indices)
        return persist(context, current.filterNot { it.index == index }, projectId)
    }

    fun move(context: Context, index: Int, direction: Int, projectId: String = "workspace"): List<StudioFilamentStoredActor> {
        require(direction == -1 || direction == 1)
        val current = load(context, projectId).toMutableList()
        require(index in current.indices)
        val target = index + direction
        if (target !in current.indices) return current
        val selected = current[index]
        current[index] = current[target]
        current[target] = selected
        return persist(context, current, projectId)
    }

    private fun persist(
        context: Context,
        actors: List<StudioFilamentStoredActor>,
        projectId: String
    ): List<StudioFilamentStoredActor> {
        require(actors.size <= MAX_ACTORS)
        val prefs = preferences(context, projectId)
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
                .remove(prefix + "_opacity").remove(prefix + "_mask_enabled")
                .remove(prefix + "_mask_center_x").remove(prefix + "_mask_center_y")
                .remove(prefix + "_mask_radius_x").remove(prefix + "_mask_radius_y")
                .remove(prefix + "_mask_feather").remove(prefix + "_blend_mode")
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
                .putFloat(prefix + "_opacity", actor.opacity.safeFraction(1f,0f,1f))
                .putBoolean(prefix + "_mask_enabled", actor.mask.enabled)
                .putFloat(prefix + "_mask_center_x", actor.mask.centerX.safeFraction(0.5f,0f,1f))
                .putFloat(prefix + "_mask_center_y", actor.mask.centerY.safeFraction(0.5f,0f,1f))
                .putFloat(prefix + "_mask_radius_x", actor.mask.radiusX.safeFraction(0.48f,0.05f,0.5f))
                .putFloat(prefix + "_mask_radius_y", actor.mask.radiusY.safeFraction(0.48f,0.05f,0.5f))
                .putFloat(prefix + "_mask_feather", actor.mask.feather.safeFraction(0.04f,0f,0.25f))
                .putString(prefix + "_blend_mode", actor.blendMode.name)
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
