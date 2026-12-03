package com.nearer.app

import android.content.Context

internal enum class StudioFilamentActorBlendMode { NORMAL, ADDITIVE, MULTIPLY }

/** Simple feathered ellipse mask applied in GPU texture space to one 3D character. */
internal data class StudioFilamentActorMask(
    val enabled: Boolean = false,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val radiusX: Float = 0.48f,
    val radiusY: Float = 0.48f,
    val feather: Float = 0.04f
)

/** Phone-local actor roster shared by the 3D preview, movie preview and final export. */
internal data class StudioFilamentStoredActor(
    val index: Int,
    val uri: String,
    val scale: Float = 1f,
    val rotationYDegrees: Float = 0f,
    val verticalOffset: Float = 0f,
    val animationIndex: Int = 0,
    /** Normalized movie-timeline in/out points; 0..1 maps to the complete movie duration. */
    val timelineStartFraction: Float = 0f,
    val timelineEndFraction: Float = 1f,
    val opacity: Float = 1f,
    val mask: StudioFilamentActorMask = StudioFilamentActorMask(),
    val blendMode: StudioFilamentActorBlendMode = StudioFilamentActorBlendMode.NORMAL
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
                    animationIndex = prefs.getInt("animation_index", 0).coerceAtLeast(0),
                    timelineStartFraction = 0f,
                    timelineEndFraction = 1f,
                    opacity = 1f,
                    mask = StudioFilamentActorMask(),
                    blendMode = StudioFilamentActorBlendMode.NORMAL
                )
            )
        }
        return (0 until count).mapNotNull { index ->
            val prefix = "actor_$index"
            prefs.getString("${prefix}_uri", null)?.let { uri ->
                val timelineStart = boundedFloat(prefs.getFloat("${prefix}_timeline_start", 0f), 0f, 0f, 0.99f)
                val timelineEnd = boundedFloat(
                    prefs.getFloat("${prefix}_timeline_end", 1f), 1f, timelineStart + 0.01f, 1f
                )
                StudioFilamentStoredActor(
                    index = index,
                    uri = uri,
                    scale = prefs.getFloat("${prefix}_scale", 1f).coerceIn(0.1f, 4f),
                    rotationYDegrees = prefs.getFloat("${prefix}_rotation_y", 0f).coerceIn(-360f, 360f),
                    verticalOffset = prefs.getFloat("${prefix}_height", 0f).coerceIn(-1f, 1f),
                    animationIndex = prefs.getInt("${prefix}_animation_index", 0).coerceAtLeast(0),
                    timelineStartFraction = timelineStart,
                    timelineEndFraction = timelineEnd,
                    opacity = boundedFloat(prefs.getFloat("${prefix}_opacity", 1f), 1f, 0f, 1f),
                    mask = StudioFilamentActorMask(
                        enabled = prefs.getBoolean("${prefix}_mask_enabled", false),
                        centerX = boundedFloat(prefs.getFloat("${prefix}_mask_center_x", 0.5f), 0.5f, 0f, 1f),
                        centerY = boundedFloat(prefs.getFloat("${prefix}_mask_center_y", 0.5f), 0.5f, 0f, 1f),
                        radiusX = boundedFloat(prefs.getFloat("${prefix}_mask_radius_x", 0.48f), 0.48f, 0.05f, 0.5f),
                        radiusY = boundedFloat(prefs.getFloat("${prefix}_mask_radius_y", 0.48f), 0.48f, 0.05f, 0.5f),
                        feather = boundedFloat(prefs.getFloat("${prefix}_mask_feather", 0.04f), 0.04f, 0f, 0.25f)
                    ),
                    blendMode = prefs.getString("${prefix}_blend_mode", StudioFilamentActorBlendMode.NORMAL.name)
                        ?.let { stored -> StudioFilamentActorBlendMode.values().firstOrNull { it.name == stored } }
                        ?: StudioFilamentActorBlendMode.NORMAL
                )
            }
        }.mapIndexed { newIndex, actor -> actor.copy(index = newIndex) }
    }

    private fun boundedFloat(value: Float, fallback: Float, minimum: Float, maximum: Float): Float =
        if (value.isFinite()) value.coerceIn(minimum, maximum) else fallback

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

    fun updateTimelineWindow(context: Context, index: Int, startFraction: Float, endFraction: Float) {
        val current = load(context)
        if (index !in current.indices) return
        val safeStart = startFraction.takeIf { it.isFinite() }?.coerceIn(0f, 0.99f) ?: 0f
        val safeEnd = endFraction.takeIf { it.isFinite() }?.coerceIn(safeStart + 0.01f, 1f) ?: 1f
        persist(context, current.map { actor ->
            if (actor.index == index) actor.copy(timelineStartFraction = safeStart, timelineEndFraction = safeEnd) else actor
        })
    }

    fun updateAppearance(context: Context, index: Int, opacity: Float, mask: StudioFilamentActorMask, blendMode: StudioFilamentActorBlendMode) {
        val current = load(context)
        if (index !in current.indices) return
        val safeOpacity = opacity.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 1f
        val safeMask = StudioFilamentActorMask(
            enabled = mask.enabled,
            centerX = mask.centerX.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f,
            centerY = mask.centerY.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f,
            radiusX = mask.radiusX.takeIf { it.isFinite() }?.coerceIn(0.05f, 0.5f) ?: 0.48f,
            radiusY = mask.radiusY.takeIf { it.isFinite() }?.coerceIn(0.05f, 0.5f) ?: 0.48f,
            feather = mask.feather.takeIf { it.isFinite() }?.coerceIn(0f, 0.25f) ?: 0.04f
        )
        persist(context, current.map { actor -> if (actor.index == index) actor.copy(opacity = safeOpacity, mask = safeMask, blendMode = blendMode) else actor })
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
                .remove("${prefix}_timeline_start")
                .remove("${prefix}_timeline_end")
                .remove("${prefix}_opacity")
                .remove("${prefix}_mask_enabled")
                .remove("${prefix}_mask_center_x")
                .remove("${prefix}_mask_center_y")
                .remove("${prefix}_mask_radius_x")
                .remove("${prefix}_mask_radius_y")
                .remove("${prefix}_mask_feather")
                .remove("${prefix}_blend_mode")
        }
        val normalized = actors.mapIndexed { index, actor ->
            val start = actor.timelineStartFraction.takeIf { it.isFinite() }?.coerceIn(0f, 0.99f) ?: 0f
            val end = actor.timelineEndFraction.takeIf { it.isFinite() }?.coerceIn(start + 0.01f, 1f) ?: 1f
            val safeMask = StudioFilamentActorMask(
                enabled = actor.mask.enabled,
                centerX = actor.mask.centerX.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f,
                centerY = actor.mask.centerY.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f,
                radiusX = actor.mask.radiusX.takeIf { it.isFinite() }?.coerceIn(0.05f, 0.5f) ?: 0.48f,
                radiusY = actor.mask.radiusY.takeIf { it.isFinite() }?.coerceIn(0.05f, 0.5f) ?: 0.48f,
                feather = actor.mask.feather.takeIf { it.isFinite() }?.coerceIn(0f, 0.25f) ?: 0.04f
            )
            actor.copy(index = index, timelineStartFraction = start, timelineEndFraction = end,
                opacity = actor.opacity.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 1f, mask = safeMask,
                blendMode = actor.blendMode)
        }
        normalized.forEach { actor ->
            val prefix = "actor_${actor.index}"
            editor.putString("${prefix}_uri", actor.uri)
                .putFloat("${prefix}_scale", actor.scale)
                .putFloat("${prefix}_rotation_y", actor.rotationYDegrees)
                .putFloat("${prefix}_height", actor.verticalOffset)
                .putInt("${prefix}_animation_index", actor.animationIndex)
                .putFloat("${prefix}_timeline_start", actor.timelineStartFraction)
                .putFloat("${prefix}_timeline_end", actor.timelineEndFraction)
                .putFloat("${prefix}_opacity", actor.opacity)
                .putBoolean("${prefix}_mask_enabled", actor.mask.enabled)
                .putFloat("${prefix}_mask_center_x", actor.mask.centerX)
                .putFloat("${prefix}_mask_center_y", actor.mask.centerY)
                .putFloat("${prefix}_mask_radius_x", actor.mask.radiusX)
                .putFloat("${prefix}_mask_radius_y", actor.mask.radiusY)
                .putFloat("${prefix}_mask_feather", actor.mask.feather)
                .putString("${prefix}_blend_mode", actor.blendMode.name)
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
