package com.nearer.app

import android.content.Context
import android.net.Uri

/** Loads the phone-local 3D Studio model and the animation chosen in the 3D preview. */
internal object StudioFilamentMovieSceneLoader {
    private const val PREFERENCES = "nearer_studio_3d_scene"
    private const val ACTOR_ID = "studio-model-0"

    fun loadRemembered(context: Context, durationMs: Long): StudioFilamentMovieScene? {
        require(durationMs in 1L..Studio3DAnimationExportPlan.MAX_DURATION_MS) {
            "The movie duration is outside the supported 3D animation range."
        }
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val uriString = preferences.getString("model_uri", null) ?: return null
        val uri = Uri.parse(uriString)
        val bytes = readLocalGlb(context, uri)
        val validation = StudioGlbValidator.validate(bytes)
        require(validation.isValid) { validation.errors.joinToString(" ") }

        val metadata = StudioGlbAnimationMetadataReader.read(validation.jsonChunk)
        require(metadata.isValid) { metadata.errors.joinToString(" ") }
        val transform = StudioFilamentTransformSettings(
            scale = preferences.getFloat("scale", 1f).coerceIn(0.1f, 4f),
            rotationYDegrees = preferences.getFloat("rotation_y", 0f).coerceIn(-360f, 360f),
            verticalOffset = preferences.getFloat("height", 0f).coerceIn(-1f, 1f)
        )
        val actor = StudioFilamentMovieActor(
            actorId = ACTOR_ID,
            glbBytes = bytes,
            zIndex = 10,
            transform = transform
        )
        val selectedIndex = preferences.getInt("animation_index", 0)
            .coerceIn(0, (metadata.animations.lastIndex).coerceAtLeast(0))
        val selectedAnimation = metadata.animations.getOrNull(selectedIndex)
        val tracks = selectedAnimation?.let { animation ->
            listOf(
                Studio3DAnimationExportTrack(
                    actorId = ACTOR_ID,
                    animationName = animation.name,
                    timelineStartMs = 0L,
                    timelineEndMs = durationMs,
                    animationDurationMs = animation.durationMs,
                    playbackRate = 1f,
                    loop = true
                )
            )
        }.orEmpty()
        return StudioFilamentMovieScene(
            durationMs = durationMs,
            frameRate = 30,
            actors = listOf(actor),
            animationTracks = tracks
        )
    }
}
