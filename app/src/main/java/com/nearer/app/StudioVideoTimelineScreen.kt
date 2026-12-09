package com.nearer.app

import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.graphics.Color
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.core.content.edit
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.Presentation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TimestampWrapper
import androidx.media3.transformer.Effects
import androidx.media3.transformer.Composition
import androidx.media3.transformer.CompositionPlayer
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.ui.PlayerView
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private data class StudioVideoClip(
    val uri: Uri,
    val name: String,
    val durationMs: Long,
    val inMs: Long = 0L,
    val outMs: Long = durationMs,
    val isImage: Boolean = false,
    val playbackSpeed: Float = 1f,
    val isFreezeFrame: Boolean = false
) {
    val sourceDurationMs: Long get() = (outMs - inMs).coerceAtLeast(0L)
    val timelineDurationMs: Long get() =
        StudioEditedClipTimingPlanner.plan(inMs, outMs, playbackSpeed)?.timelineDurationMs ?: 0L
}

@androidx.media3.common.util.UnstableApi
@androidx.media3.common.util.ExperimentalApi
@Composable
internal fun StudioVideoTimelineScreen(projectId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val projectPreferences = remember(context, projectId) { context.getSharedPreferences("nearer_studio_video_timeline_$projectId", android.content.Context.MODE_PRIVATE) }
    val restoredResult = remember(context, projectId) {
        StudioVideoProjectCodec.decodeResult(projectPreferences.getString("project_v1", null))
    }
    val restoredProject = restoredResult.project
    var message by remember { mutableStateOf("Add video clips, arrange their order, trim each clip and optionally lay music underneath.") }
    if (!restoredResult.canEdit) {
        val explanation = when (restoredResult.status) {
            StudioVideoProjectLoadStatus.UNSUPPORTED_VERSION ->
                "This movie was saved with a newer project format${restoredResult.storedVersion?.let { " (version $it)" } ?: ""}. This version of NeaRer cannot safely edit it. The saved project has been left untouched. Update NeaRer before editing it."
            StudioVideoProjectLoadStatus.CORRUPT ->
                "NeaRer could not read this movie's saved edit data. It has not overwritten the saved data. Go back to your movie list and keep this project while the issue is investigated."
            else -> "This movie cannot be edited safely right now. Its saved data has been left untouched."
        }
        Column(
            modifier = Modifier.fillMaxSize().background(Midnight).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "‹  STUDIO",
                color = Mint,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp)
            )
            Surface(color = Panel, shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("MOVIE PROTECTED", color = Gold, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(explanation, color = White, fontSize = 13.sp, lineHeight = 20.sp)
                    Text("No edit or autosave has been run for this project.", color = Mint, fontSize = 11.sp)
                    Button(
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)
                    ) {
                        Text("BACK TO MY MOVIES", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }
    val clips = remember(context, projectId) {
        mutableStateListOf<StudioVideoClip>().apply {
            addAll(restoredProject.clips.map { saved -> StudioVideoClip(Uri.parse(saved.uri), saved.name, saved.durationMs, saved.inMs, saved.outMs, saved.isImage, saved.playbackSpeed, saved.isFreezeFrame) })
        }
    }
    var backgroundAudio by remember(context, projectId) { mutableStateOf(restoredProject.backgroundAudioUri?.let { Uri.parse(it) }) }
    var backgroundName by remember(context, projectId) { mutableStateOf(restoredProject.backgroundAudioName) }
    var unavailableClipUris by remember(context, projectId) { mutableStateOf(emptySet<String>()) }
    var backgroundAudioUnavailable by remember(context, projectId) { mutableStateOf(false) }
    var pendingRelinkClipIndex by remember { mutableStateOf<Int?>(null) }
    var exported by remember { mutableStateOf<File?>(null) }
    var freezingClipIndex by remember { mutableStateOf<Int?>(null) }

    // Check persisted document permissions away from the UI thread. Missing media stays in
    // the project; it is never silently removed or replaced during recovery.
    LaunchedEffect(projectId, clips.map { it.uri.toString() }, backgroundAudio?.toString()) {
        val clipUris = clips.map { it.uri.toString() }
        val audioUri = backgroundAudio?.toString()
        fun hasReadableSource(raw: String): Boolean = runCatching {
            val uri = Uri.parse(raw)
            if (uri.scheme == "file") {
                File(uri.path.orEmpty()).isFile
            } else {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
            }
        }.getOrDefault(false)
        val unavailable = withContext(Dispatchers.IO) { clipUris.filterNot(::hasReadableSource).toSet() }
        val audioMissing = audioUri?.let { source -> withContext(Dispatchers.IO) { !hasReadableSource(source) } } ?: false
        unavailableClipUris = unavailable
        backgroundAudioUnavailable = audioMissing
    }
    LaunchedEffect(projectId, clips.map { StudioVideoClipState(it.uri.toString(), it.name, it.durationMs, it.inMs, it.outMs, it.isImage, it.playbackSpeed, it.isFreezeFrame) }, backgroundAudio?.toString(), backgroundName) {
        val project = StudioVideoProjectState(
            clips = clips.map { StudioVideoClipState(it.uri.toString(), it.name, it.durationMs, it.inMs, it.outMs, it.isImage, it.playbackSpeed, it.isFreezeFrame) },
            backgroundAudioUri = backgroundAudio?.toString(),
            backgroundAudioName = backgroundName
        )
        val encoded = StudioVideoProjectCodec.encode(project)
        // Register before dispatching disk work. A cancelled IO save may still finish its
        // blocking commit, so the generation prevents it from replacing a newer edit.
        val saveGeneration = StudioVideoProjectAutosave.beginSave(projectId)
        // Once this edit has been registered, finish its durable write even if the
        // editor effect is cancelled by navigation or a newer edit. Generations
        // still ensure only the newest snapshot is allowed to win.
        val saveResult = withContext(NonCancellable + Dispatchers.IO) {
            StudioVideoProjectAutosave.save(
                context, projectId, encoded, System.currentTimeMillis(), saveGeneration
            )
        }
        if (saveResult != StudioVideoProjectAutosaveResult.SAVED) {
            message = when (saveResult) {
                StudioVideoProjectAutosaveResult.PREFERENCES_WRITE_FAILED ->
                    "NeaRer could not confirm that your latest movie edits were saved. Check phone storage before leaving this project."
                StudioVideoProjectAutosaveResult.SAVED_LIBRARY_NOT_UPDATED ->
                    "Your movie edits were saved on this phone, but the movie list could not be updated. Keep the app open and check phone storage."
                StudioVideoProjectAutosaveResult.SAVED,
                StudioVideoProjectAutosaveResult.SUPERSEDED -> message
            }
        }
    }
    val exportQualityPreferences = remember(context, projectId) {
        context.getSharedPreferences("nearer_studio_export_quality_$projectId", android.content.Context.MODE_PRIVATE)
    }
    var exportQuality by remember(context, projectId) {
        mutableStateOf(runCatching {
            StudioExportQuality.valueOf(exportQualityPreferences.getString("quality", StudioExportQuality.ORIGINAL.name)!!)
        }.getOrDefault(StudioExportQuality.ORIGINAL))
    }
    LaunchedEffect(projectId, exportQuality) {
        exportQualityPreferences.edit().putString("quality", exportQuality.name).apply()
        exported = null
    }
    val movieVoicePreferences = remember(context, projectId) {
        context.getSharedPreferences("nearer_studio_movie_vocal_style_$projectId", android.content.Context.MODE_PRIVATE)
    }
    var movieVocalProfile by remember(context, projectId) {
        mutableStateOf(movieVoicePreferences.getString("profile", null)?.let { stored ->
            runCatching { StudioVocalProfile.valueOf(stored) }.getOrNull()
        })
    }
    LaunchedEffect(projectId, movieVocalProfile) {
        movieVoicePreferences.edit { putString("profile", movieVocalProfile?.name) }
        exported = null
    }
    val manualMaskPreferences = remember(context, projectId) {
        context.getSharedPreferences("nearer_studio_manual_subject_mask_$projectId", android.content.Context.MODE_PRIVATE)
    }
    var manualMaskEnabled by remember(context, projectId) { mutableStateOf(manualMaskPreferences.getBoolean("enabled", false)) }
    var maskCenterX by remember(context, projectId) { mutableStateOf(manualMaskPreferences.getFloat("center_x", 0.5f).coerceIn(0.05f, 0.95f)) }
    var maskCenterY by remember(context, projectId) { mutableStateOf(manualMaskPreferences.getFloat("center_y", 0.5f).coerceIn(0.05f, 0.95f)) }
    var maskRadiusX by remember(context, projectId) { mutableStateOf(manualMaskPreferences.getFloat("radius_x", 0.22f).coerceIn(0.05f, 0.45f)) }
    var maskRadiusY by remember(context, projectId) { mutableStateOf(manualMaskPreferences.getFloat("radius_y", 0.38f).coerceIn(0.05f, 0.48f)) }
    var maskFeather by remember(context, projectId) { mutableStateOf(manualMaskPreferences.getFloat("feather", 0.025f).coerceIn(0f, 0.25f)) }
    var subjectScale by remember(context, projectId) { mutableStateOf(manualMaskPreferences.getFloat("scale", 1f).coerceIn(0.25f, 4f)) }
    var subjectRotation by remember(context, projectId) { mutableStateOf(manualMaskPreferences.getFloat("rotation", 0f).coerceIn(-180f, 180f)) }
    val meshWarpPreferences = remember(context, projectId) {
        context.getSharedPreferences("nearer_studio_mesh_warp_$projectId", android.content.Context.MODE_PRIVATE)
    }
    val meshWarpPins = remember(context, projectId) {
        mutableStateListOf<StudioMeshWarpPin>().apply {
            val storedCount = meshWarpPreferences.getInt("pin_count", 0)
            if (storedCount > 0) {
                repeat(storedCount.coerceAtMost(StudioMeshWarpPlanner.MAX_PINS)) { index ->
                    add(
                        StudioMeshWarpPin(
                            id = meshWarpPreferences.getString("pin_${index}_id", "manual-shape-warp-$index") ?: "manual-shape-warp-$index",
                            centerX = meshWarpPreferences.getFloat("pin_${index}_center_x", 0.5f).coerceIn(0f, 1f),
                            centerY = meshWarpPreferences.getFloat("pin_${index}_center_y", 0.5f).coerceIn(0f, 1f),
                            offsetX = meshWarpPreferences.getFloat("pin_${index}_offset_x", 0f).coerceIn(-0.25f, 0.25f),
                            offsetY = meshWarpPreferences.getFloat("pin_${index}_offset_y", 0f).coerceIn(-0.25f, 0.25f),
                            radius = meshWarpPreferences.getFloat("pin_${index}_radius", 0.18f).coerceIn(0.01f, 0.5f)
                        )
                    )
                }
            } else {
                // Migrate the original single-point settings without changing the user's saved edit.
                add(
                    StudioMeshWarpPin(
                        id = "manual-shape-warp-0",
                        centerX = meshWarpPreferences.getFloat("center_x", 0.5f).coerceIn(0f, 1f),
                        centerY = meshWarpPreferences.getFloat("center_y", 0.5f).coerceIn(0f, 1f),
                        offsetX = meshWarpPreferences.getFloat("offset_x", 0f).coerceIn(-0.25f, 0.25f),
                        offsetY = meshWarpPreferences.getFloat("offset_y", 0f).coerceIn(-0.25f, 0.25f),
                        radius = meshWarpPreferences.getFloat("radius", 0.18f).coerceIn(0.01f, 0.5f)
                    )
                )
            }
        }
    }
    val meshWarpKeyframes = remember(context, projectId) {
        mutableStateOf(runCatching {
            val count = meshWarpPreferences.getInt("keyframe_count", 0).coerceIn(0, 12_800)
            buildMap<Int, List<StudioMeshWarpKeyframe>> {
                val grouped = mutableMapOf<Int, MutableList<StudioMeshWarpKeyframe>>()
                repeat(count) { frameIndex ->
                    val prefix = "keyframe_$frameIndex"
                    val clipIndex = meshWarpPreferences.getInt("${prefix}_clip", 0).coerceAtLeast(0)
                    val timeMs = meshWarpPreferences.getLong("${prefix}_time", 0L)
                    val pinCount = meshWarpPreferences.getInt("${prefix}_pin_count", 0).coerceIn(0, StudioMeshWarpPlanner.MAX_PINS)
                    val pins = buildList {
                        repeat(pinCount) { pinIndex ->
                            val pinPrefix = "${prefix}_pin_$pinIndex"
                            add(StudioMeshWarpPin(
                                id = meshWarpPreferences.getString("${pinPrefix}_id", null) ?: return@repeat,
                                centerX = meshWarpPreferences.getFloat("${pinPrefix}_cx", 0.5f),
                                centerY = meshWarpPreferences.getFloat("${pinPrefix}_cy", 0.5f),
                                offsetX = meshWarpPreferences.getFloat("${pinPrefix}_ox", 0f),
                                offsetY = meshWarpPreferences.getFloat("${pinPrefix}_oy", 0f),
                                radius = meshWarpPreferences.getFloat("${pinPrefix}_r", 0.18f)
                            ))
                        }
                    }
                    if (timeMs >= 0L && pins.size == pinCount && pinCount > 0) {
                        grouped.getOrPut(clipIndex) { mutableListOf() }.add(StudioMeshWarpKeyframe(timeMs, pins))
                    }
                }
                grouped.forEach { (clipIndex, frames) -> put(clipIndex, frames.sortedBy { it.timeMs }) }
            }
        }.getOrDefault(emptyMap()))
    }
    var meshWarpKeyframeClipIndex by remember(context, projectId) { mutableStateOf(0) }
    var meshWarpKeyframeTimeMs by remember(context, projectId) { mutableStateOf(0f) }
    var selectedMeshWarpPinIndex by remember(context, projectId) { mutableStateOf(0) }
    val selectedMeshWarpPin = meshWarpPins.getOrNull(selectedMeshWarpPinIndex) ?: meshWarpPins.first()
    var meshWarpEnabled by remember(context, projectId) { mutableStateOf(meshWarpPreferences.getBoolean("enabled", false)) }
    var motionTrackingBusy by remember(projectId) { mutableStateOf(false) }
    var motionTrackingMessage by remember(projectId) {
        mutableStateOf("Choose a video clip and a shape point. Tracking runs on this phone.")
    }
    LaunchedEffect(projectId, meshWarpEnabled, meshWarpPins.toList()) {
        val editor = meshWarpPreferences.edit()
            .putBoolean("enabled", meshWarpEnabled)
            .putInt("pin_count", meshWarpPins.size)
        meshWarpPins.forEachIndexed { index, pin ->
            editor.putFloat("pin_${index}_center_x", pin.centerX)
                .putFloat("pin_${index}_center_y", pin.centerY)
                .putFloat("pin_${index}_offset_x", pin.offsetX)
                .putFloat("pin_${index}_offset_y", pin.offsetY)
                .putFloat("pin_${index}_radius", pin.radius)
                .putString("pin_${index}_id", pin.id)
        }
        // Keep the first-point keys readable by older NeaRer builds.
        meshWarpPins.firstOrNull()?.let { first ->
            editor.putFloat("center_x", first.centerX).putFloat("center_y", first.centerY)
                .putFloat("offset_x", first.offsetX).putFloat("offset_y", first.offsetY)
                .putFloat("radius", first.radius)
        }
        editor.apply()
        exported = null
    }
    LaunchedEffect(projectId, meshWarpKeyframes.value) {
        val flattened = meshWarpKeyframes.value.toSortedMap().flatMap { (clipIndex, frames) ->
            frames.sortedBy { it.timeMs }.map { clipIndex to it }
        }.take(12_800)
        val editor = meshWarpPreferences.edit().putInt("keyframe_count", flattened.size)
        flattened.forEachIndexed { frameIndex, (clipIndex, frame) ->
            val prefix = "keyframe_$frameIndex"
            editor.putInt("${prefix}_clip", clipIndex)
                .putLong("${prefix}_time", frame.timeMs)
                .putInt("${prefix}_pin_count", frame.pins.size)
            frame.pins.forEachIndexed { pinIndex, pin ->
                val pinPrefix = "${prefix}_pin_$pinIndex"
                editor.putString("${pinPrefix}_id", pin.id)
                    .putFloat("${pinPrefix}_cx", pin.centerX)
                    .putFloat("${pinPrefix}_cy", pin.centerY)
                    .putFloat("${pinPrefix}_ox", pin.offsetX)
                    .putFloat("${pinPrefix}_oy", pin.offsetY)
                    .putFloat("${pinPrefix}_r", pin.radius)
            }
        }
        editor.apply()
        exported = null
    }
    LaunchedEffect(projectId, manualMaskEnabled, maskCenterX, maskCenterY, maskRadiusX, maskRadiusY, maskFeather, subjectScale, subjectRotation) {
        manualMaskPreferences.edit()
            .putBoolean("enabled", manualMaskEnabled)
            .putFloat("center_x", maskCenterX).putFloat("center_y", maskCenterY)
            .putFloat("radius_x", maskRadiusX).putFloat("radius_y", maskRadiusY)
            .putFloat("feather", maskFeather).putFloat("scale", subjectScale)
            .putFloat("rotation", subjectRotation).apply()
        exported = null
    }
    val photoMotionPreferences = remember(context, projectId) {
        context.getSharedPreferences("nearer_studio_photo_motion_$projectId", android.content.Context.MODE_PRIVATE)
    }
    var photoMotionEnabled by remember(context, projectId) {
        mutableStateOf(photoMotionPreferences.getBoolean("enabled", false))
    }
    LaunchedEffect(projectId, photoMotionEnabled) {
        photoMotionPreferences.edit().putBoolean("enabled", photoMotionEnabled).apply()
        exported = null
    }
    var advancedTools by remember(context, projectId) { mutableStateOf(false) }
    var selectedEditorSection by remember(context, projectId) { mutableStateOf("Clips") }
    var selectedTimelineClipIndex by remember(context, projectId) { mutableStateOf(0) }
    var exporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableStateOf<Int?>(null) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    val exportScope = rememberCoroutineScope()
    var exportPendingFile by remember { mutableStateOf<File?>(null) }
    var exportCancellationRequested by remember { mutableStateOf(false) }
    val gradePreferences = remember(context, projectId) { context.getSharedPreferences("nearer_studio_video_grade_$projectId", android.content.Context.MODE_PRIVATE) }
    val restoredGrade = remember(context, projectId) { StudioVideoGradeCodec.decode(gradePreferences.getString("grade_v1", null)) }
    var brightness by remember(context, projectId) { mutableStateOf(restoredGrade.brightness) }
    var contrast by remember(context, projectId) { mutableStateOf(restoredGrade.contrast) }
    var saturation by remember(context, projectId) { mutableStateOf(restoredGrade.saturation) }
    val chromaPreferences = remember(context, projectId) { context.getSharedPreferences("nearer_studio_chroma_$projectId", android.content.Context.MODE_PRIVATE) }
    var chromaKeyEnabled by remember(context, projectId) { mutableStateOf(chromaPreferences.getBoolean("enabled", false)) }
    var chromaKeyColor by remember(context, projectId) { mutableStateOf(chromaPreferences.getInt("key_color", android.graphics.Color.GREEN)) }
    var chromaTolerance by remember(context, projectId) { mutableStateOf(chromaPreferences.getFloat("tolerance", 0.22f).coerceIn(0f, 1f)) }
    var chromaSoftness by remember(context, projectId) { mutableStateOf(chromaPreferences.getFloat("softness", 0.12f).coerceIn(0.001f, 1f)) }
    var chromaDespill by remember(context, projectId) { mutableStateOf(chromaPreferences.getFloat("despill", 0.65f).coerceIn(0f, 1f)) }
    var replacementBackground by remember(context, projectId) { mutableStateOf(chromaPreferences.getString("background_uri", null)?.let(Uri::parse)) }
    var backgroundLayout by remember(context, projectId) {
        mutableStateOf(runCatching {
            StudioReplacementBackgroundLayout.valueOf(chromaPreferences.getString("background_layout", StudioReplacementBackgroundLayout.FULL_FRAME.name)!!)
        }.getOrDefault(StudioReplacementBackgroundLayout.FULL_FRAME))
    }
    val textPreferences = remember(context, projectId) { context.getSharedPreferences("nearer_studio_video_text_$projectId", android.content.Context.MODE_PRIVATE) }
    var textOverlay by remember(context, projectId) { mutableStateOf(StudioVideoTextOverlayCodec.decode(textPreferences.getString("overlay_v1", null))) }
    val captionPreferences = remember(context, projectId) { context.getSharedPreferences("nearer_studio_video_captions_$projectId", android.content.Context.MODE_PRIVATE) }
    val captionLayers = remember(context, projectId) {
        mutableStateListOf<StudioVideoCaptionLayer>().apply {
            addAll(StudioVideoCaptionCodec.decode(captionPreferences.getString("captions_v1", null)))
        }
    }
    LaunchedEffect(projectId, captionLayers.toList()) {
        captionPreferences.edit().putString("captions_v1", StudioVideoCaptionCodec.encode(captionLayers.toList())).apply()
        withContext(Dispatchers.IO) { StudioProjectLibraryStore(context).touch(projectId) }
    }
    val transitionPreferences = remember(context, projectId) { context.getSharedPreferences("nearer_studio_video_transitions_$projectId", android.content.Context.MODE_PRIVATE) }
    var transitionStyle by remember(context, projectId) {
        mutableStateOf(runCatching {
            StudioVideoTransitionStyle.valueOf(transitionPreferences.getString("style", StudioVideoTransitionStyle.CUT.name)!!)
        }.getOrDefault(StudioVideoTransitionStyle.CUT))
    }
    var transitionDurationMs by remember(context, projectId) { mutableStateOf(transitionPreferences.getInt("duration_ms", 350).coerceIn(200, 1_000)) }
    LaunchedEffect(projectId, transitionStyle, transitionDurationMs) {
        transitionPreferences.edit().putString("style", transitionStyle.name).putInt("duration_ms", transitionDurationMs).apply()
        withContext(Dispatchers.IO) { StudioProjectLibraryStore(context).touch(projectId) }
    }
    val particlePreferences = remember(context, projectId) {
        context.getSharedPreferences("nearer_studio_particles_$projectId", android.content.Context.MODE_PRIVATE)
    }
    var selectedParticlePreset by remember(context, projectId) {
        mutableStateOf(particlePreferences.getString("preset", null)?.let { stored ->
            runCatching { StudioParticlePreset.valueOf(stored) }.getOrNull()
        })
    }
    LaunchedEffect(projectId, selectedParticlePreset) {
        particlePreferences.edit().putString("preset", selectedParticlePreset?.name).apply()
        withContext(Dispatchers.IO) { StudioProjectLibraryStore(context).touch(projectId) }
    }
    val multiTrackStore = remember(context, projectId) { StudioMultiTrackProjectStore(context, projectId) }
    var multiTrackProject by remember(context, projectId) { mutableStateOf(multiTrackStore.read()) }
    var musicMuted by remember(context, projectId) {
        mutableStateOf(multiTrackProject.tracks.firstOrNull { it.id == "audio-music" }?.muted ?: false)
    }
    var videoTrackLocked by remember(context, projectId) {
        mutableStateOf(multiTrackProject.tracks.firstOrNull { it.id == "video-main" }?.locked ?: false)
    }

    // One history snapshot covers the clip sequence and every layer whose indices/timing
    // depend on that sequence. A short debounce groups slider drags into one undo step.
    fun buildTimelineUndoSnapshot() = StudioTimelineUndoSnapshot(
        clips = clips.map { clip ->
            StudioVideoClipState(
                uri = clip.uri.toString(), name = clip.name, durationMs = clip.durationMs,
                inMs = clip.inMs, outMs = clip.outMs, isImage = clip.isImage,
                playbackSpeed = clip.playbackSpeed, isFreezeFrame = clip.isFreezeFrame
            )
        },
        backgroundAudioUri = backgroundAudio?.toString(),
        backgroundAudioName = backgroundName,
        musicMuted = musicMuted,
        videoTrackLocked = videoTrackLocked,
        brightness = brightness,
        contrast = contrast,
        saturation = saturation,
        chromaKeyEnabled = chromaKeyEnabled,
        chromaKeyColor = chromaKeyColor,
        chromaTolerance = chromaTolerance,
        chromaSoftness = chromaSoftness,
        chromaDespill = chromaDespill,
        replacementBackgroundUri = replacementBackground?.toString(),
        backgroundLayout = backgroundLayout,
        manualMaskEnabled = manualMaskEnabled,
        maskCenterX = maskCenterX,
        maskCenterY = maskCenterY,
        maskRadiusX = maskRadiusX,
        maskRadiusY = maskRadiusY,
        maskFeather = maskFeather,
        subjectScale = subjectScale,
        subjectRotation = subjectRotation,
        meshWarpEnabled = meshWarpEnabled,
        meshWarpPins = meshWarpPins.toList(),
        meshWarpKeyframes = meshWarpKeyframes.value.mapValues { (_, frames) -> frames.toList() },
        photoMotionEnabled = photoMotionEnabled,
        textOverlay = textOverlay,
        captionLayers = captionLayers.toList(),
        transitionStyle = transitionStyle,
        transitionDurationMs = transitionDurationMs,
        selectedParticlePreset = selectedParticlePreset,
        movieVocalProfile = movieVocalProfile,
        exportQuality = exportQuality,
        multiTrackProject = multiTrackProject
    )

    val timelineHistory = remember(context, projectId) { StudioTimelineUndoHistory<StudioTimelineUndoSnapshot>(40) }
    var timelineHistoryBaseline by remember(projectId) { mutableStateOf(buildTimelineUndoSnapshot()) }
    var timelineHistoryRevision by remember(projectId) { mutableStateOf(0) }
    val currentTimelineUndoSnapshot = buildTimelineUndoSnapshot()

    LaunchedEffect(projectId, currentTimelineUndoSnapshot) {
        delay(350L)
        if (currentTimelineUndoSnapshot != timelineHistoryBaseline) {
            timelineHistory.record(timelineHistoryBaseline, currentTimelineUndoSnapshot)
            timelineHistoryBaseline = currentTimelineUndoSnapshot
            timelineHistoryRevision++
        }
    }

    fun restoreTimelineUndoSnapshot(snapshot: StudioTimelineUndoSnapshot) {
        clips.clear()
        clips.addAll(snapshot.clips.map { saved ->
            StudioVideoClip(
                uri = Uri.parse(saved.uri), name = saved.name, durationMs = saved.durationMs,
                inMs = saved.inMs, outMs = saved.outMs, isImage = saved.isImage,
                playbackSpeed = saved.playbackSpeed, isFreezeFrame = saved.isFreezeFrame
            )
        })
        backgroundAudio = snapshot.backgroundAudioUri?.let(Uri::parse)
        backgroundName = snapshot.backgroundAudioName
        musicMuted = snapshot.musicMuted
        videoTrackLocked = snapshot.videoTrackLocked
        brightness = snapshot.brightness
        contrast = snapshot.contrast
        saturation = snapshot.saturation
        chromaKeyEnabled = snapshot.chromaKeyEnabled
        chromaKeyColor = snapshot.chromaKeyColor
        chromaTolerance = snapshot.chromaTolerance
        chromaSoftness = snapshot.chromaSoftness
        chromaDespill = snapshot.chromaDespill
        replacementBackground = snapshot.replacementBackgroundUri?.let(Uri::parse)
        backgroundLayout = snapshot.backgroundLayout
        manualMaskEnabled = snapshot.manualMaskEnabled
        maskCenterX = snapshot.maskCenterX
        maskCenterY = snapshot.maskCenterY
        maskRadiusX = snapshot.maskRadiusX
        maskRadiusY = snapshot.maskRadiusY
        maskFeather = snapshot.maskFeather
        subjectScale = snapshot.subjectScale
        subjectRotation = snapshot.subjectRotation
        meshWarpEnabled = snapshot.meshWarpEnabled
        meshWarpPins.clear()
        meshWarpPins.addAll(snapshot.meshWarpPins)
        meshWarpKeyframes.value = snapshot.meshWarpKeyframes
        photoMotionEnabled = snapshot.photoMotionEnabled
        textOverlay = snapshot.textOverlay
        captionLayers.clear()
        captionLayers.addAll(snapshot.captionLayers)
        transitionStyle = snapshot.transitionStyle
        transitionDurationMs = snapshot.transitionDurationMs
        selectedParticlePreset = snapshot.selectedParticlePreset
        movieVocalProfile = snapshot.movieVocalProfile
        exportQuality = snapshot.exportQuality
        snapshot.multiTrackProject?.let { savedProject ->
            multiTrackProject = savedProject
            exportScope.launch {
                val saved = withContext(Dispatchers.IO) { multiTrackStore.write(savedProject) }
                if (!saved) message = "The restored audio lanes could not be saved."
            }
        }
        timelineHistoryBaseline = snapshot
        timelineHistoryRevision++
        exported = null
    }

    fun undoTimelineEdit() {
        val current = buildTimelineUndoSnapshot()
        // Include an edit still inside the debounce window before stepping backwards.
        if (current != timelineHistoryBaseline) {
            timelineHistory.record(timelineHistoryBaseline, current)
            timelineHistoryBaseline = current
        }
        val previous = timelineHistory.undo(current) ?: return
        restoreTimelineUndoSnapshot(previous)
        message = "Undid the last movie edit. You can redo it."
    }

    fun redoTimelineEdit() {
        val current = buildTimelineUndoSnapshot()
        val next = timelineHistory.redo(current) ?: return
        restoreTimelineUndoSnapshot(next)
        message = "Restored the movie edit."
    }
    LaunchedEffect(projectId, clips.toList(), backgroundAudio?.toString(), musicMuted, videoTrackLocked, captionLayers.toList(), brightness, contrast, saturation, textOverlay, selectedParticlePreset) {
        delay(250L)
        var videoCursor = 0L
        val videoItems = clips.mapIndexed { index, clip ->
            val item = StudioTimelineItem(
                id = StudioVideoClipItemIdentity.id(index, clip.uri.toString()),
                sourceUri = clip.uri.toString(),
                timelineStartMs = videoCursor,
                sourceInMs = clip.inMs,
                sourceOutMs = clip.outMs,
                playbackSpeed = clip.playbackSpeed
            )
            videoCursor = (videoCursor + clip.timelineDurationMs).coerceAtMost(86_400_000L)
            item
        }
        val textItems = buildList {
            if (textOverlay.text.isNotBlank() && videoCursor > 0L) {
                add(StudioTimelineItem("main-title", null, 0L, 0L, videoCursor))
            }
            captionLayers.forEachIndexed { index, layer ->
                val clipOffset = clips.take(layer.clipIndex.coerceIn(0, clips.size)).sumOf { it.timelineDurationMs }
                val duration = (layer.endMs - layer.startMs).coerceAtLeast(1L)
                if (layer.clipIndex in clips.indices && layer.text.isNotBlank()) {
                    add(StudioTimelineItem("caption-${layer.id.ifBlank { index.toString() }}", null,
                        (clipOffset + layer.startMs).coerceAtMost(86_400_000L), 0L, duration))
                }
            }
        }
        val effectItems = if (videoCursor > 0L && (brightness != 0f || contrast != 0f || saturation != 0f || selectedParticlePreset != null)) {
            listOf(StudioTimelineItem("colour-grade", null, 0L, 0L, videoCursor))
        } else emptyList()
        val synchronized = StudioMultiTrackEditor.fromVideoSources(
            videos = videoItems,
            audioUri = backgroundAudio?.toString(),
            audioDurationMs = videoCursor,
            audioMuted = musicMuted,
            textItems = textItems,
            effectItems = effectItems
        )
        // Keep user-created audio and secondary picture rows when generated main lanes refresh.
        val withPreservedLanes = StudioMultiTrackVideoLanePlanner.preserveSecondaryLanes(
            generated = synchronized,
            previous = multiTrackProject
        )
        val withVideoLock = StudioMultiTrackEditor.setLocked(withPreservedLanes, "video-main", videoTrackLocked) ?: withPreservedLanes
        multiTrackProject = withVideoLock
        val saved = withContext(Dispatchers.IO) { multiTrackStore.write(withVideoLock) }
        if (!saved) message = "Your movie is still editable, but the multi-track backup could not be saved. Check phone storage and try again."
    }
    fun videoEffects(clipIndex: Int = 0) = buildList<androidx.media3.common.Effect> {
        // The same draw-command bridge feeds the live player and Transformer export.
        val visualNodes = buildList {
            if (chromaKeyEnabled) add(StudioVisualEffectNode(
                id = "chroma-key",
                kind = StudioVisualEffectKind.CHROMA_KEY,
                parameters = mapOf("tolerance" to chromaTolerance, "softness" to chromaSoftness, "despill" to chromaDespill),
                keyColorArgb = chromaKeyColor
            ))
            if (saturation != 0f) add(StudioVisualEffectNode(
                id = "colour-saturation",
                kind = StudioVisualEffectKind.COLOR_GRADE,
                parameters = mapOf("saturation" to (1f + saturation / 100f))
            ))
        }
        val sourceClip = clips.getOrNull(clipIndex)
        val fallbackDrawCommand = StudioVisualDrawCommand(
            trackId = "video-main",
            itemId = sourceClip?.let { StudioVideoClipItemIdentity.id(clipIndex, it.uri.toString()) } ?: "preview-clip-$clipIndex",
            sourceUri = sourceClip?.uri?.toString().orEmpty(),
            sourceTimeUs = (sourceClip?.inMs ?: 0L) * 1_000L,
            zIndex = 0,
            sourceKind = StudioVisualSourceKind.VIDEO,
            blendMode = StudioVisualBlendMode.NORMAL,
            transform = StudioVisualTransform(
                x = 0f, y = 0f, scaleX = 1f, scaleY = 1f,
                rotationDegrees = 0f, opacity = 1f,
                cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f,
                blurRadius = 0f, maskFeather = 0f
            ),
            masks = emptyList(),
            effects = emptyList()
        )
        val timelineDrawCommand = sourceClip?.let {
            StudioMovieTimelineFrameBridge.commandForClip(
                project = multiTrackProject,
                clipIndex = clipIndex,
                sourceUri = it.uri.toString()
            )
        }
        val baseDrawCommand = timelineDrawCommand ?: fallbackDrawCommand
        val drawCommand = baseDrawCommand.copy(
            transform = baseDrawCommand.transform.copy(
                scaleX = if (manualMaskEnabled) subjectScale else baseDrawCommand.transform.scaleX,
                scaleY = if (manualMaskEnabled) subjectScale else baseDrawCommand.transform.scaleY,
                rotationDegrees = if (manualMaskEnabled) subjectRotation else baseDrawCommand.transform.rotationDegrees,
                maskFeather = if (manualMaskEnabled) maskFeather else baseDrawCommand.transform.maskFeather
            ),
            masks = if (manualMaskEnabled) listOf(
                StudioMaskLayer(
                    id = "manual-subject-ellipse",
                    mask = StudioMask.Ellipse(
                        maskCenterX, maskCenterY,
                        maskRadiusX.coerceAtMost(minOf(maskCenterX, 1f - maskCenterX)),
                        maskRadiusY.coerceAtMost(minOf(maskCenterY, 1f - maskCenterY))
                    ),
                    feather = maskFeather
                )
            ) else baseDrawCommand.masks,
            effects = visualNodes
        )
        exportQuality.targetHeight?.let { height -> add(Presentation.createForHeight(height)) }
        val compiledVisualEffects = StudioVisualRenderBridge.compile(drawCommand)
        check(compiledVisualEffects.isValid) {
            "The selected visual effects cannot be rendered: ${compiledVisualEffects.errors.joinToString(" ")}"
        }
        addAll(compiledVisualEffects.effects)
        if (photoMotionEnabled && sourceClip?.isImage == true && !sourceClip.isFreezeFrame) {
            add(StudioPhotoMotionEffect(StudioPhotoMotionPlanner.kenBurnsZoomIn(sourceClip.timelineDurationMs.coerceAtLeast(1L))))
        }
        if (meshWarpEnabled) add(
            StudioMeshWarpEffect(
                StudioMeshWarpSettings(meshWarpPins.toList(), meshWarpKeyframes.value[clipIndex].orEmpty())
            )
        )
        if (brightness != 0f) add(Brightness(brightness))
        if (contrast != 0f) add(Contrast(contrast))
        selectedParticlePreset?.let { preset ->
            if (sourceClip != null) {
                val clipDurationUs = sourceClip.timelineDurationMs.coerceAtLeast(1L) * 1_000L
                val emitter = StudioParticlePresets.defaultEmitter(
                    id = "particle-${preset.name.lowercase()}-$clipIndex",
                    seed = projectId.hashCode().toLong() xor clipIndex.toLong(),
                    preset = preset,
                    startTimeUs = 0L,
                    endTimeUs = clipDurationUs
                )
                add(StudioParticleMedia3OverlayFactory.create(listOf(emitter)))
            }
        }
        if (textOverlay.text.isNotBlank()) {
            val caption = SpannableString(textOverlay.text)
            caption.setSpan(ForegroundColorSpan(textOverlay.colorArgb), 0, caption.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            caption.setSpan(BackgroundColorSpan(Color.argb(150, 8, 14, 22)), 0, caption.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            caption.setSpan(StyleSpan(Typeface.BOLD), 0, caption.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            val anchorY = when (textOverlay.verticalPosition) { 0 -> 0.78f; 1 -> 0f; else -> -0.78f }
            val settings = StaticOverlaySettings.Builder()
                .setOverlayFrameAnchor(0f, 0f)
                .setBackgroundFrameAnchor(0f, anchorY)
                .setScale(0.85f, 0.85f)
                .build()
            add(OverlayEffect(listOf(TextOverlay.createStaticTextOverlay(caption, settings))))
        }
        val timedLayers = captionLayers.filter { it.clipIndex == clipIndex && it.text.isNotBlank() }
        if (timedLayers.isNotEmpty()) add(OverlayEffect(timedLayers.map { StudioTimedTextOverlay(it) }))
        if (transitionStyle == StudioVideoTransitionStyle.FADE_TO_BLACK && clips.size > 1) {
            val clip = clips.getOrNull(clipIndex)
            if (clip != null) {
                StudioVideoTransitionPlanner.plan(
                    clipDurationMs = clip.timelineDurationMs,
                    transitionDurationMs = transitionDurationMs,
                    includeFadeIn = clipIndex > 0,
                    includeFadeOut = clipIndex < clips.lastIndex
                ).forEach { segment ->
                    add(TimestampWrapper(Brightness(segment.brightness), segment.startUs, segment.endUs))
                }
            }
        }
    }
    LaunchedEffect(projectId, brightness, contrast, saturation) {
        gradePreferences.edit().putString("grade_v1", StudioVideoGradeCodec.encode(StudioVideoGrade(brightness, contrast, saturation))).apply()
        withContext(Dispatchers.IO) { StudioProjectLibraryStore(context).touch(projectId) }
    }
    LaunchedEffect(projectId, chromaKeyEnabled, chromaKeyColor, chromaTolerance, chromaSoftness, chromaDespill, replacementBackground?.toString(), backgroundLayout) {
        chromaPreferences.edit()
            .putBoolean("enabled", chromaKeyEnabled)
            .putInt("key_color", chromaKeyColor)
            .putFloat("tolerance", chromaTolerance)
            .putFloat("softness", chromaSoftness)
            .putFloat("despill", chromaDespill)
            .putString("background_uri", replacementBackground?.toString())
            .putString("background_layout", backgroundLayout.name)
            .apply()
        withContext(Dispatchers.IO) { StudioProjectLibraryStore(context).touch(projectId) }
    }
    LaunchedEffect(projectId, textOverlay) {
        textPreferences.edit().putString("overlay_v1", StudioVideoTextOverlayCodec.encode(textOverlay)).apply()
        withContext(Dispatchers.IO) { StudioProjectLibraryStore(context).touch(projectId) }
    }
    LaunchedEffect(context) {
        withContext(Dispatchers.IO) {
            StudioExportFiles.cleanupAbandoned(File(context.filesDir, "studio-exports"))
        }
    }
    val latestExportJob by rememberUpdatedState(exportJob)
    DisposableEffect(projectId) {
        onDispose {
            // The coordinator cancels the active codec/render stage and removes all intermediate files.
            latestExportJob?.cancel()
        }
    }

    val player = remember(context, projectId) { ExoPlayer.Builder(context).build() }
    val compositionPlayer = remember(context, projectId) {
        CompositionPlayer.Builder(context)
            // Foreground video plus replacement image/video are separate visual sequences.
            // The default SingleInputVideoGraph cannot composite both input streams.
            .setVideoGraphFactory(StudioMultipleInputVideoGraph.Factory())
            .build()
    }
    var useCompositionPreview by remember(context, projectId) { mutableStateOf(false) }
    var compositionPreviewFailed by remember(context, projectId) { mutableStateOf(false) }
    var previewSceneFingerprint by remember(context, projectId) { mutableStateOf<String?>(null) }
    var previewFrameRate by remember(context, projectId) { mutableStateOf(StudioMovieFrameRateResolver.DEFAULT_FRAME_RATE) }

    val remembered3DModelUri = context.getSharedPreferences(
        if (projectId == "workspace") "nearer_studio_3d_scene" else "nearer_studio_3d_scene_$projectId",
        android.content.Context.MODE_PRIVATE
    ).getString("model_uri", null)

    LaunchedEffect(clips.toList()) {
        previewFrameRate = withContext(Dispatchers.IO) {
            StudioMovieFrameRateResolver.resolve(
                context,
                clips.firstOrNull { !it.isImage }?.uri,
                hasSpeedAdjustedVideo = clips.any { !it.isImage && it.playbackSpeed != 1f }
            )
        }
    }

    fun speedProviderForClip(speed: Float): SpeedProvider = object : SpeedProvider {
        override fun getSpeed(timeUs: Long): Float = speed.coerceIn(0.25f, 4f)
        override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
    }

    fun mediaItemForClip(clip: StudioVideoClip): MediaItem {
        val builder = MediaItem.Builder().setUri(clip.uri)
        if (clip.isImage) {
            builder.setImageDurationMs(clip.sourceDurationMs.coerceAtLeast(1L))
        } else {
            builder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.inMs)
                    .setEndPositionMs(clip.outMs)
                    .build()
            )
        }
        return builder.build()
    }

    DisposableEffect(projectId, player, compositionPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                compositionPreviewFailed = true
                useCompositionPreview = false
                message = if (remembered3DModelUri != null) {
                    "The full movie preview could not start. The regular clip view does not show your 3D characters or their appearance effects. Your saved scene is unchanged; reopen the movie to try the full preview again."
                } else {
                    "Layered preview is not supported for this media combination on this phone. The regular clip preview remains available."
                }
            }
        }
        compositionPlayer.addListener(listener)
        onDispose {
            compositionPlayer.removeListener(listener)
            player.release()
            compositionPlayer.release()
        }
    }


    LaunchedEffect(projectId, clips.toList(), multiTrackProject, exportQuality, photoMotionEnabled, manualMaskEnabled, maskCenterX, maskCenterY, maskRadiusX, maskRadiusY, maskFeather, subjectScale, subjectRotation, meshWarpEnabled, meshWarpPins.toList(), meshWarpKeyframes.value, brightness, contrast, saturation, chromaKeyEnabled, chromaKeyColor, chromaTolerance, chromaSoftness, chromaDespill, replacementBackground?.toString(), backgroundAudio?.toString(), musicMuted, textOverlay, captionLayers.toList(), transitionStyle, transitionDurationMs, compositionPreviewFailed, selectedParticlePreset, remembered3DModelUri) {
        player.setVideoEffects(videoEffects(player.currentMediaItemIndex.coerceAtLeast(0)))
        player.setPlaybackSpeed(clips.getOrNull(player.currentMediaItemIndex.coerceAtLeast(0))?.playbackSpeed ?: 1f)
        if (clips.isEmpty()) {
            player.clearMediaItems()
            useCompositionPreview = false
            previewSceneFingerprint = null
        } else {
            useCompositionPreview = false
            previewSceneFingerprint = null
            val hasExtraVideoRows = multiTrackProject.tracks.any { it.kind == StudioTrackKind.VIDEO && it.id != "video-main" && it.items.isNotEmpty() }
            val canLayerPreview = ((((chromaKeyEnabled || manualMaskEnabled) && replacementBackground != null) || transitionStyle == StudioVideoTransitionStyle.CROSSFADE || (photoMotionEnabled && clips.any { it.isImage && !it.isFreezeFrame }) || remembered3DModelUri != null || hasExtraVideoRows) && !compositionPreviewFailed)
            val layered = if (canLayerPreview) runCatching {
                val movieDurationMs = if (transitionStyle == StudioVideoTransitionStyle.CROSSFADE) {
                    (StudioCrossfadeCompositionPlanner.plan(clips.map { it.timelineDurationMs }, transitionDurationMs).durationUs / 1_000L).coerceAtLeast(1L)
                } else clips.sumOf { it.timelineDurationMs }.coerceAtLeast(1L)
                val videoItems = clips.mapIndexed { clipIndex, clip ->
                    val mediaItem = mediaItemForClip(clip)
                    val editedBuilder = EditedMediaItem.Builder(mediaItem)
                        .setDurationUs(StudioEditedClipTimingPlanner.plan(clip.inMs, clip.outMs, clip.playbackSpeed)?.sourceDurationUs ?: error("Clip trim or playback speed is invalid."))
                    if (clip.isImage) editedBuilder.setFrameRate(30)
                    else if (clip.playbackSpeed != 1f) {
                        editedBuilder.setSpeed(speedProviderForClip(clip.playbackSpeed))
                        editedBuilder.setFrameRate(60)
                    }
                    editedBuilder.setEffects(Effects(emptyList(), videoEffects(clipIndex))).build()
                }
                val useCrossfade = transitionStyle == StudioVideoTransitionStyle.CROSSFADE
                val crossfadeComposition = if (useCrossfade) {
                    StudioCrossfadeMedia3SequenceBuilder.build(
                        items = videoItems,
                        clipDurationsMs = clips.map { it.timelineDurationMs },
                        transitionDurationMs = transitionDurationMs,
                        replacementBackgroundLayout = replacementBackground
                            ?.takeIf { chromaKeyEnabled || manualMaskEnabled }
                            ?.let { backgroundLayout }
                    )
                } else null
                val sequences = mutableListOf<EditedMediaItemSequence>()
                if (crossfadeComposition != null) sequences.addAll(crossfadeComposition.videoSequences)
                else sequences.add(EditedMediaItemSequence.Builder(videoItems).build())

                if (replacementBackground != null && (chromaKeyEnabled || manualMaskEnabled)) {
                    val backgroundUri = replacementBackground!!
                    val backgroundMime = context.contentResolver.getType(backgroundUri).orEmpty()
                    val backgroundIsImage = backgroundMime.startsWith("image/")
                    val backgroundMedia = if (backgroundIsImage) {
                        MediaItem.Builder().setUri(backgroundUri).setImageDurationMs(movieDurationMs).build()
                    } else MediaItem.fromUri(backgroundUri)
                    val backgroundEditedBuilder = EditedMediaItem.Builder(backgroundMedia).setRemoveAudio(true)
                    if (!backgroundIsImage) {
                        val backgroundDurationMs = withContext(Dispatchers.IO) {
                            val retriever = MediaMetadataRetriever()
                            try {
                                retriever.setDataSource(context, backgroundUri)
                                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                                    ?: error("Could not read the replacement video's duration.")
                            } finally { runCatching { retriever.release() } }
                        }
                        require(backgroundDurationMs > 0L) { "Replacement background video has no readable duration." }
                        backgroundEditedBuilder.setDurationUs(backgroundDurationMs * 1_000L)
                    }
                    sequences.add(EditedMediaItemSequence.Builder(listOf(backgroundEditedBuilder.build()))
                        .setIsLooping(!backgroundIsImage).build())
                }

                val previewHasReplacementBackground = replacementBackground != null && (chromaKeyEnabled || manualMaskEnabled)
                val previewOverlayAssembly = if (hasExtraVideoRows) {
                    val backgroundLayouts = if (previewHasReplacementBackground) {
                        StudioReplacementBackgroundLayoutPlanner.layouts(backgroundLayout)
                    } else emptyList()
                    val baseInputCount = (crossfadeComposition?.videoSequences?.size ?: 1) +
                        if (previewHasReplacementBackground) 1 else 0
                    val baseLayouts = if (crossfadeComposition != null) {
                        val foregroundTemplate = backgroundLayouts.firstOrNull()
                            ?: StudioCompositorLayerLayout(0, -1f, -1f, 1f, 1f, zIndex = 1)
                        crossfadeComposition.plan.clips.map { window ->
                            foregroundTemplate.copy(inputId = window.inputId, zIndex = clips.size - window.inputId)
                        } + if (previewHasReplacementBackground) {
                            listOf(backgroundLayouts.last().copy(inputId = clips.size, zIndex = 0))
                        } else emptyList()
                    } else if (previewHasReplacementBackground) {
                        backgroundLayouts
                    } else {
                        listOf(StudioCompositorLayerLayout(0, -1f, -1f, 1f, 1f, zIndex = 0))
                    }
                    StudioMultiTrackVideoSequenceAssembler.build(
                        project = multiTrackProject,
                        baseInputCount = baseInputCount,
                        baseLayouts = baseLayouts,
                        crossfadeTransitions = crossfadeComposition?.plan?.transitions ?: emptyList(),
                        speedProviderForSpeed = { speed -> speedProviderForClip(speed) }
                    ).also { assembly ->
                        require(assembly.isValid) {
                            "Extra video rows cannot be previewed: ${assembly.errors.joinToString(" ")}"
                        }
                    }
                } else null
                previewOverlayAssembly?.let { sequences.addAll(it.sequences) }

                if (backgroundAudio != null && !musicMuted) {
                    val musicUri = backgroundAudio!!
                    val musicDurationMs = withContext(Dispatchers.IO) {
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(context, musicUri)
                            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                                ?: error("Could not read the music track duration.")
                        } finally { runCatching { retriever.release() } }
                    }
                    require(musicDurationMs > 0L) { "Music track has no readable duration." }
                    val musicItem = EditedMediaItem.Builder(MediaItem.fromUri(musicUri))
                        .setDurationUs(musicDurationMs * 1_000L)
                        .build()
                    sequences.add(EditedMediaItemSequence.Builder(listOf(musicItem)).setIsLooping(true).build())
                }
                val compositionBuilder = Composition.Builder(sequences)
                if (remembered3DModelUri != null) {
                    val scene = withContext(Dispatchers.IO) {
                        StudioFilamentMovieSceneLoader.loadRemembered(
                            context = context,
                            durationMs = movieDurationMs,
                            frameRate = StudioMovieFrameRateResolver.resolve(
                                context,
                                clips.firstOrNull { !it.isImage }?.uri,
                                hasSpeedAdjustedVideo = clips.any { !it.isImage && it.playbackSpeed != 1f }
                            ),
                            projectId = projectId
                        )
                    }
                    if (scene != null) {
                        previewSceneFingerprint = StudioMovieSceneParityPolicy.fingerprint(scene)
                        compositionBuilder.setEffects(
                            Effects(emptyList(), listOf(StudioFilamentMovieGlEffect(scene)))
                        )
                    } else {
                        previewSceneFingerprint = null
                    }
                }
                when {
                    previewOverlayAssembly != null -> compositionBuilder
                        .setVideoCompositorSettings(previewOverlayAssembly.compositorSettings)
                    crossfadeComposition != null -> compositionBuilder
                        .setVideoCompositorSettings(crossfadeComposition.compositorSettings)
                    replacementBackground != null && (chromaKeyEnabled || manualMaskEnabled) -> compositionBuilder
                        .setVideoCompositorSettings(StudioMedia3VideoCompositorSettings(StudioReplacementBackgroundLayoutPlanner.layouts(backgroundLayout)))
                }
                val composition = compositionBuilder.build()
                compositionPlayer.setComposition(composition)
                compositionPlayer.prepare()
                compositionPlayer.playWhenReady = false
                true
            }.onFailure { failure ->
                compositionPreviewFailed = true
                message = if (remembered3DModelUri != null) {
                    "The full movie preview could not be prepared: ${failure.message ?: "unsupported media combination"}. The regular clip view will not show your 3D characters or appearance effects. Your saved scene is unchanged."
                } else {
                    "Layered preview could not be prepared: ${failure.message ?: "unsupported media combination"}. The regular clip preview remains available."
                }
            }.getOrDefault(false) else false

            if (layered) {
                useCompositionPreview = true
            } else {
                useCompositionPreview = false
                val previewItems = clips.map { clip ->
                    mediaItemForClip(clip)
                }
                player.setMediaItems(previewItems)
                player.prepare()
                player.playWhenReady = false
            }
        }
    }

    DisposableEffect(projectId, player, clips.size, exportQuality, photoMotionEnabled, manualMaskEnabled, maskCenterX, maskCenterY, maskRadiusX, maskRadiusY, maskFeather, subjectScale, subjectRotation, meshWarpEnabled, meshWarpPins.toList(), meshWarpKeyframes.value, brightness, contrast, saturation, chromaKeyEnabled, chromaKeyColor, chromaTolerance, chromaSoftness, chromaDespill, textOverlay, captionLayers.toList(), transitionStyle, transitionDurationMs, selectedParticlePreset) {
        val captionListener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val index = player.currentMediaItemIndex.coerceAtLeast(0)
                player.setVideoEffects(videoEffects(index))
                player.setPlaybackSpeed(clips.getOrNull(index)?.playbackSpeed ?: 1f)
            }
        }
        player.addListener(captionListener)
        onDispose { player.removeListener(captionListener) }
    }

    val activePreviewPlayer: Player = if (useCompositionPreview) compositionPlayer else player
    val movieClipDurations = remember(clips.toList()) { clips.map { it.timelineDurationMs } }
    val movieDurationForScrub = remember(movieClipDurations, transitionStyle, transitionDurationMs) {
        if (transitionStyle == StudioVideoTransitionStyle.CROSSFADE) {
            (StudioCrossfadeCompositionPlanner.plan(movieClipDurations, transitionDurationMs).durationUs / 1_000L).coerceAtLeast(1L)
        } else StudioMovieTimelineNavigation.durationMs(movieClipDurations)
    }
    var previewTimelinePositionMs by remember(projectId) { mutableStateOf(0L) }

    fun currentMoviePositionMs(): Long {
        if (activePreviewPlayer === compositionPlayer) {
            return activePreviewPlayer.currentPosition.coerceIn(0L, movieDurationForScrub)
        }
        val index = activePreviewPlayer.currentMediaItemIndex
        if (index < 0) return if (activePreviewPlayer.playbackState == Player.STATE_ENDED) movieDurationForScrub else 0L
        val before = movieClipDurations.take(index).sum()
        return (before + activePreviewPlayer.currentPosition).coerceIn(0L, movieDurationForScrub)
    }

    fun seekMovieTimeline(requestedMs: Long) {
        if (movieClipDurations.isEmpty()) return
        val location = StudioMovieTimelineNavigation.locate(requestedMs, movieClipDurations) ?: return
        if (activePreviewPlayer === compositionPlayer) {
            compositionPlayer.seekTo(0, location.moviePositionMs)
        } else {
            player.seekTo(location.clipIndex, location.clipPositionMs)
        }
        previewTimelinePositionMs = location.moviePositionMs
    }

    LaunchedEffect(activePreviewPlayer, movieClipDurations) {
        while (true) {
            previewTimelinePositionMs = currentMoviePositionMs()
            delay(80L)
        }
    }

    // Extra local audio lanes are previewed by bounded, independent platform players and
    // continuously aligned to the movie playhead. Export still mixes every valid lane.
    val previewAudioCues = remember(multiTrackProject) {
        StudioMoviePreviewAudioPolicy.cues(multiTrackProject.tracks)
    }
    LaunchedEffect(activePreviewPlayer, previewAudioCues) {
        val lanePlayers = previewAudioCues.map { cue ->
            ExoPlayer.Builder(context).build().also { lanePlayer ->
                lanePlayer.setMediaItem(
                    MediaItem.Builder().setUri(Uri.parse(cue.sourceUri))
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(cue.sourceInMs)
                                .setEndPositionMs(cue.sourceOutMs)
                                .build()
                        ).build()
                )
                lanePlayer.setPlaybackSpeed(cue.playbackSpeed)
                lanePlayer.volume = cue.volume
                lanePlayer.prepare()
            }
        }
        try {
            while (true) {
                val moviePosition = currentMoviePositionMs()
                previewAudioCues.forEachIndexed { index, cue ->
                    val lanePlayer = lanePlayers[index]
                    val sourcePosition = StudioMoviePreviewAudioPolicy.sourcePositionMs(cue, moviePosition)
                    if (sourcePosition == null || !activePreviewPlayer.isPlaying) {
                        lanePlayer.playWhenReady = false
                    } else if (lanePlayer.playbackState == Player.STATE_READY) {
                        val relativePosition = (sourcePosition - cue.sourceInMs).coerceAtLeast(0L)
                        if (kotlin.math.abs(lanePlayer.currentPosition - relativePosition) > 120L) {
                            lanePlayer.seekTo(relativePosition)
                        }
                        val localTimelineMs = (moviePosition - cue.timelineStartMs).coerceAtLeast(0L)
                        val totalFrames = studioAudioMillisecondsToFrames(cue.timelineDurationMs, 48_000)
                        val localFrame = studioAudioMillisecondsToFrames(localTimelineMs, 48_000)
                        val fadeInFrames = studioAudioMillisecondsToFrames(cue.fadeInMs, 48_000)
                        val fadeOutFrames = studioAudioMillisecondsToFrames(cue.fadeOutMs, 48_000)
                        lanePlayer.volume = studioAudioGainAtFrame(
                            localFrame, totalFrames, cue.volume, fadeInFrames, fadeOutFrames
                        ).coerceIn(0f, 1f)
                        lanePlayer.playWhenReady = true
                    }
                }
                delay(40L)
            }
        } finally {
            lanePlayers.forEach { it.release() }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { selected ->
        selected.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (clips.none { it.uri == uri } && clips.size < 12) {
                    val retriever = MediaMetadataRetriever()
                    val duration = try {
                        retriever.setDataSource(context, uri)
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    } finally { runCatching { retriever.release() } }
                    if (duration > 500L) {
                        val name = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        } ?: "Video clip ${clips.size + 1}"
                        clips.add(StudioVideoClip(uri, name, duration))
                        selectedTimelineClipIndex = clips.lastIndex
                    }
                }
            }.onFailure { message = "A selected video could not be read: ${it.message ?: "unsupported video"}" }
        }
        exported = null
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { selected ->
        selected.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (clips.none { it.uri == uri } && clips.size < 12) {
                    val name = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: "Photo ${clips.size + 1}"
                    clips.add(StudioVideoClip(uri, name, 5_000L, isImage = true))
                    selectedTimelineClipIndex = clips.lastIndex
                }
            }.onFailure { message = "A selected photo could not be read: ${it.message ?: "unsupported image"}" }
        }
        exported = null
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            backgroundAudio = uri
            backgroundName = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: "Background audio"
            exported = null
        }.onFailure { message = "Could not access background audio: ${it.message}" }
    }
    val additionalVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                .onFailure { message = "Could not keep access to that video: ${it.message}" }
            if (runCatching { context.contentResolver.getType(uri).orEmpty().startsWith("video/") }.getOrDefault(false)) {
                exportScope.launch {
                    runCatching {
                        require(multiTrackProject.tracks.count { it.kind == StudioTrackKind.VIDEO && it.id != "video-main" } < StudioMultiTrackVideoLanePlanner.MAX_SECONDARY_LANES) {
                            "A movie can have up to eight extra video rows."
                        }
                        require(multiTrackProject.tracks.filter { it.kind == StudioTrackKind.VIDEO && it.id != "video-main" }.sumOf { it.items.size } < StudioMultiTrackVideoLanePlanner.MAX_ITEMS) {
                            "This movie already has the maximum number of extra video clips."
                        }
                        val durationMs = withContext(Dispatchers.IO) {
                            val retriever = MediaMetadataRetriever()
                            try {
                                retriever.setDataSource(context, uri)
                                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                                    ?: error("Could not read the video duration.")
                            } finally { runCatching { retriever.release() } }
                        }
                        require(durationMs > 500L) { "The selected video is too short or could not be read." }
                        val name = withContext(Dispatchers.IO) {
                            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                                if (cursor.moveToFirst()) cursor.getString(0) else null
                            }
                        } ?: "Overlay video"
                        val lane = StudioTimelineTrack(
                            id = "video-overlay-${UUID.randomUUID()}",
                            name = name.take(80).ifBlank { "Extra video" },
                            kind = StudioTrackKind.VIDEO,
                            items = listOf(StudioTimelineItem(
                                id = "video-item-${UUID.randomUUID()}",
                                sourceUri = uri.toString(),
                                timelineStartMs = 0L,
                                sourceInMs = 0L,
                                sourceOutMs = durationMs
                            ))
                        )
                        val updated = multiTrackProject.copy(
                            tracks = multiTrackProject.tracks + lane,
                            durationMs = maxOf(multiTrackProject.durationMs, durationMs)
                        )
                        require(withContext(Dispatchers.IO) { multiTrackStore.write(updated) }) {
                            "The extra video row could not be saved on this phone."
                        }
                        multiTrackProject = updated
                        exported = null
                        message = "Added $name as an extra video row. It is saved; layered preview and final export are still being connected."
                    }.onFailure { message = "Could not add that extra video row: ${it.message ?: "unsupported video"}" }
                }
            } else {
                message = "Choose a video file such as MP4 or MOV."
            }
        }
    }
    val additionalAudioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                .onFailure { message = "Could not keep access to that audio file: ${it.message}" }
            if (runCatching { context.contentResolver.getType(uri).orEmpty().startsWith("audio/") }.getOrDefault(false)) {
                exportScope.launch {
                    runCatching {
                        val durationMs = withContext(Dispatchers.IO) {
                            val retriever = MediaMetadataRetriever()
                            try {
                                retriever.setDataSource(context, uri)
                                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                            } finally { runCatching { retriever.release() } }
                        }
                        require(durationMs > 0L) { "NeaRer could not read the audio duration." }
                        val name = withContext(Dispatchers.IO) {
                            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                                if (cursor.moveToFirst()) cursor.getString(0) else null
                            }
                        } ?: "Audio track"
                        val laneNumber = multiTrackProject.tracks.count { it.kind == StudioTrackKind.AUDIO && it.id != "audio-music" } + 1
                        val lane = StudioTimelineTrack(
                            id = "audio-${UUID.randomUUID()}",
                            name = name.take(80).ifBlank { "Audio $laneNumber" },
                            kind = StudioTrackKind.AUDIO,
                            items = listOf(StudioTimelineItem(
                                id = "audio-item-${UUID.randomUUID()}",
                                sourceUri = uri.toString(),
                                timelineStartMs = 0L,
                                sourceInMs = 0L,
                                sourceOutMs = durationMs
                            ))
                        )
                        val updated = multiTrackProject.copy(
                            tracks = multiTrackProject.tracks + lane,
                            durationMs = maxOf(multiTrackProject.durationMs, durationMs)
                        )
                        multiTrackProject = updated
                        val saved = withContext(Dispatchers.IO) { multiTrackStore.write(updated) }
                        require(saved) { "The new audio lane could not be saved on this phone." }
                        exported = null
                        message = "Added $name as a separate audio lane."
                    }.onFailure { message = "Could not add that audio lane: ${it.message ?: "unsupported audio"}" }
                }
            } else {
                message = "Choose an audio file such as MP3, M4A or WAV."
            }
        }
    }

    val replacementBackgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            replacementBackground = uri
            exported = null
        }.onFailure { message = "Could not access replacement background: ${it.message}" }
    }

    val relinkClipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val index = pendingRelinkClipIndex
        pendingRelinkClipIndex = null
        if (uri != null && index != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val oldClip = clips.getOrNull(index) ?: return@runCatching
                val replacementDuration = if (oldClip.isImage) oldClip.durationMs else {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    } finally { runCatching { retriever.release() } }
                }
                val trim = StudioMediaRelinkPolicy.trimWindow(oldClip.inMs, oldClip.outMs, replacementDuration)
                    ?: error("The selected file is too short or cannot be read.")
                val name = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: oldClip.name
                clips[index] = oldClip.copy(uri = uri, name = name, durationMs = replacementDuration, inMs = trim.inMs, outMs = trim.outMs)
                exported = null
                message = "Source restored for ${oldClip.name}. Check the trim because the replacement may have a different length."
            }.onFailure { message = "Could not restore this source: ${it.message ?: "unsupported file"}" }
        }
    }

    Column(Modifier.fillMaxSize().background(Midnight).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (backgroundAudioUnavailable) {
            Surface(color = Panel, shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("MUSIC SOURCE NOT AVAILABLE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("Your movie and edits are still saved. Choose the music file again to reconnect it.", color = Muted, fontSize = 9.sp)
                    }
                    Button(onClick = { audioPicker.launch(arrayOf("audio/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)) {
                        Text("FIND MUSIC", fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("‹  Studio", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
            Text("Movie Studio", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(if (clips.isEmpty()) "MOVIE PREVIEW" else "PREVIEW · ${clips.size} CLIPS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (clips.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().height(238.dp)) {
                AndroidView(factory = { viewContext -> PlayerView(viewContext).apply { this.player = activePreviewPlayer; useController = true } },
                    update = { it.player = activePreviewPlayer }, modifier = Modifier.fillMaxSize())
                if (manualMaskEnabled) {
                    Canvas(Modifier.fillMaxSize()) {
                        val centerX = size.width * maskCenterX
                        val centerY = size.height * maskCenterY
                        val radiusX = size.width * maskRadiusX.coerceAtMost(minOf(maskCenterX, 1f - maskCenterX))
                        val radiusY = size.height * maskRadiusY.coerceAtMost(minOf(maskCenterY, 1f - maskCenterY))
                        drawOval(
                            color = Gold,
                            topLeft = androidx.compose.ui.geometry.Offset(centerX - radiusX, centerY - radiusY),
                            size = androidx.compose.ui.geometry.Size(radiusX * 2f, radiusY * 2f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                        )
                        drawLine(Gold, androidx.compose.ui.geometry.Offset(centerX - 7.dp.toPx(), centerY), androidx.compose.ui.geometry.Offset(centerX + 7.dp.toPx(), centerY), strokeWidth = 1.dp.toPx())
                        drawLine(Gold, androidx.compose.ui.geometry.Offset(centerX, centerY - 7.dp.toPx()), androidx.compose.ui.geometry.Offset(centerX, centerY + 7.dp.toPx()), strokeWidth = 1.dp.toPx())
                    }
                }
            }
            Surface(color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("MOVIE PLAYHEAD", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("${formatStudioTimelineTime(previewTimelinePositionMs)} / ${formatStudioTimelineTime(movieDurationForScrub)}",
                            color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Canvas(Modifier.fillMaxWidth().height(24.dp)) {
                        val total = movieDurationForScrub.coerceAtLeast(1L).toFloat()
                        val y = size.height * 0.62f
                        for (tick in 0..20) {
                            val x = size.width * tick / 20f
                            val major = tick % 5 == 0
                            drawLine(
                                color = if (major) Gold else Muted,
                                start = androidx.compose.ui.geometry.Offset(x, y - if (major) 9.dp.toPx() else 4.dp.toPx()),
                                end = androidx.compose.ui.geometry.Offset(x, y + 4.dp.toPx()),
                                strokeWidth = if (major) 1.5.dp.toPx() else 1.dp.toPx()
                            )
                        }
                        val playheadX = size.width * (previewTimelinePositionMs / total).coerceIn(0f, 1f)
                        drawLine(Gold, androidx.compose.ui.geometry.Offset(playheadX, 0f),
                            androidx.compose.ui.geometry.Offset(playheadX, size.height), strokeWidth = 2.dp.toPx())
                    }
                    Slider(
                        value = previewTimelinePositionMs.coerceIn(0L, movieDurationForScrub.coerceAtLeast(1L)).toFloat(),
                        onValueChange = {
                            val snapSegments = if (transitionStyle == StudioVideoTransitionStyle.CROSSFADE) listOf(movieDurationForScrub) else movieClipDurations
                            seekMovieTimeline(StudioMovieTimelineNavigation.snapToFrame(it.toLong(), previewFrameRate, snapSegments))
                        },
                        valueRange = 0f..movieDurationForScrub.coerceAtLeast(1L).toFloat()
                    )
                    val previewFps = previewFrameRate
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { seekMovieTimeline(StudioMovieTimelineNavigation.stepFrame(previewTimelinePositionMs, previewFps, -1, movieDurationForScrub)) },
                            modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)) {
                            Text("− 1 FRAME", fontSize = 9.sp)
                        }
                        Button(onClick = { seekMovieTimeline(StudioMovieTimelineNavigation.stepFrame(previewTimelinePositionMs, previewFps, 1, movieDurationForScrub)) },
                            modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) {
                            Text("+ 1 FRAME", fontSize = 9.sp)
                        }
                    }
                    Text("Frame stepping uses the source video cadence (${previewFrameRate} fps); nearby clip joins snap into place.", color = Muted, fontSize = 9.sp)
                }
            }

        } else Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
            Text("Your preview will appear here after you add video clips.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(18.dp))
        }
        if (clips.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("YOUR TIMELINE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("Tap a clip to jump to it", color = Muted, fontSize = 9.sp)
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    clips.forEachIndexed { index, clip ->
                        val clipStartMs = clips.take(index).sumOf { it.timelineDurationMs }
                        val clipEndMs = clipStartMs + clip.timelineDurationMs
                        val isCurrent = previewTimelinePositionMs >= clipStartMs && previewTimelinePositionMs < clipEndMs
                        val isSelected = selectedTimelineClipIndex == index
                        Surface(
                            color = if (isSelected) Panel else Midnight,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clickable {
                                selectedTimelineClipIndex = index
                                seekMovieTimeline(clipStartMs)
                            }
                        ) {
                            Column(Modifier.width(112.dp).padding(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(if (clip.isImage) "PHOTO ${index + 1}" else "VIDEO ${index + 1}",
                                    color = if (isCurrent) Gold else Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(clip.name, color = White, fontSize = 10.sp, maxLines = 1)
                                Text(formatStudioTimelineTime(clip.timelineDurationMs), color = Muted, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Make your movie", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("● Saved on this phone", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
        }
        Surface(color = Panel, shape = RoundedCornerShape(13.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { undoTimelineEdit() },
                    enabled = timelineHistoryRevision >= 0 && (timelineHistory.canUndo || currentTimelineUndoSnapshot != timelineHistoryBaseline),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint, disabledContainerColor = Midnight, disabledContentColor = Muted)
                ) { Text("↶ Undo", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                Button(
                    onClick = { redoTimelineEdit() },
                    enabled = timelineHistoryRevision >= 0 && currentTimelineUndoSnapshot == timelineHistoryBaseline && timelineHistory.canRedo,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold, disabledContainerColor = Midnight, disabledContentColor = Muted)
                ) { Text("Redo ↷", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Clips", "Audio", "Text", "Effects", "Export").forEach { section ->
                Button(
                    onClick = { selectedEditorSection = section },
                    modifier = Modifier.width(76.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 9.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedEditorSection == section) Gold else Panel,
                        contentColor = if (selectedEditorSection == section) Midnight else White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) { Text(section, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        if (selectedEditorSection == "Effects") {
        Surface(color = Panel, shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Quick looks", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("cinema", "blockbuster", "warm").mapNotNull { StudioCinematicLookCatalog.find(it) }.forEach { look ->
                        Button(onClick = {
                            brightness = look.brightness
                            contrast = look.contrast
                            saturation = look.saturation
                            selectedParticlePreset = look.particlePreset
                            exported = null
                        }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) {
                            Text(look.label, fontSize = 9.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
        Button(
            onClick = { advancedTools = !advancedTools },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)
        ) {
            Text(if (advancedTools) "Hide advanced tools" else "Show advanced tools")
        }
        if (advancedTools || brightness != 0f || contrast != 0f || saturation != 0f) {
        Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Colour and picture", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Fine-tune the look of your whole sequence. These same adjustments are used in the preview and final render.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                Text("READY-MADE LOOKS", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                StudioCinematicLookCatalog.all.chunked(3).forEach { lookRow ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        lookRow.forEach { look ->
                            Button(
                                onClick = {
                                    brightness = look.brightness
                                    contrast = look.contrast
                                    saturation = look.saturation
                                    selectedParticlePreset = look.particlePreset
                                    exported = null
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)
                            ) { Text(look.label, fontSize = 8.sp, maxLines = 1) }
                        }
                    }
                }
                Text("BRIGHTNESS  ·  ${((brightness + 0.5f) * 100).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Slider(value = brightness, onValueChange = { brightness = it; exported = null }, valueRange = -0.5f..0.5f)
                Text("CONTRAST  ·  ${((contrast + 0.5f) * 100).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Slider(value = contrast, onValueChange = { contrast = it; exported = null }, valueRange = -0.5f..0.5f)
                Text("SATURATION  ·  ${saturation.toInt()}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Slider(value = saturation, onValueChange = { saturation = it; exported = null }, valueRange = -50f..50f)
                Button(onClick = { brightness = 0f; contrast = 0f; saturation = 0f; exported = null }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) { Text("RESET COLOUR") }
            }
        }
        }
        if (advancedTools || chromaKeyEnabled) {
        Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Replace the background", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Remove a green or blue studio backdrop with an offline GPU keyer, soften the edge and reduce colour spill. Choose a replacement image or video underneath your subject.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                Button(onClick = { chromaKeyEnabled = !chromaKeyEnabled; exported = null },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = if (chromaKeyEnabled) Mint else Midnight, contentColor = if (chromaKeyEnabled) Midnight else White)) {
                    Text(if (chromaKeyEnabled) "CHROMA KEY · ON" else "TURN ON CHROMA KEY")
                }
                if (chromaKeyEnabled) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("GREEN" to android.graphics.Color.GREEN, "BLUE" to 0xFF0000FF.toInt()).forEach { (label, color) ->
                            Button(onClick = { chromaKeyColor = color; exported = null }, modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = if (chromaKeyColor == color) Mint else Midnight,
                                    contentColor = if (chromaKeyColor == color) Midnight else White)) { Text(label) }
                        }
                    }
                    Text("KEY TOLERANCE · ${(chromaTolerance * 100).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = chromaTolerance, onValueChange = { chromaTolerance = it; exported = null }, valueRange = 0.05f..0.65f)
                    Text("EDGE SOFTNESS · ${(chromaSoftness * 100).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = chromaSoftness, onValueChange = { chromaSoftness = it.coerceAtLeast(0.001f); exported = null }, valueRange = 0.01f..0.4f)
                    Text("SPILL CLEANUP · ${(chromaDespill * 100).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = chromaDespill, onValueChange = { chromaDespill = it; exported = null }, valueRange = 0f..1f)
                    Text(replacementBackground?.lastPathSegment ?: "No replacement background selected", color = if (replacementBackground == null) Gold else Mint, fontSize = 10.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Button(onClick = { replacementBackgroundPicker.launch(arrayOf("image/*", "video/*")) }, modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)) { Text("CHOOSE BACKGROUND") }
                        if (replacementBackground != null) Button(onClick = { replacementBackground = null; exported = null },
                            colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) { Text("REMOVE") }
                    }
                    Text("BACKGROUND LAYOUT", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Button(onClick = { backgroundLayout = StudioReplacementBackgroundLayout.FULL_FRAME; exported = null },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (backgroundLayout == StudioReplacementBackgroundLayout.FULL_FRAME) Mint else Midnight,
                                contentColor = if (backgroundLayout == StudioReplacementBackgroundLayout.FULL_FRAME) Midnight else White
                            )) { Text("FULL BACKGROUND", fontSize = 9.sp) }
                        Button(onClick = { backgroundLayout = StudioReplacementBackgroundLayout.PICTURE_IN_PICTURE; exported = null },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (backgroundLayout == StudioReplacementBackgroundLayout.PICTURE_IN_PICTURE) Mint else Midnight,
                                contentColor = if (backgroundLayout == StudioReplacementBackgroundLayout.PICTURE_IN_PICTURE) Midnight else White
                            )) { Text("PICTURE-IN-PICTURE", fontSize = 9.sp) }
                    }
                    Text(
                        if (backgroundLayout == StudioReplacementBackgroundLayout.PICTURE_IN_PICTURE)
                            "The replacement appears as a lower-right inset through transparent keyed areas."
                        else
                            "The replacement fills the frame behind your transparent keyed subject.",
                        color = Muted, fontSize = 9.sp, lineHeight = 14.sp
                    )
                }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select and adjust part of the picture", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Place an oval mask over a person or object yourself. This uses ordinary graphics—no automatic person detection or AI. Choose a background to see through the masked area.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                Button(
                    onClick = { manualMaskEnabled = !manualMaskEnabled; exported = null },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = if (manualMaskEnabled) Mint else Midnight, contentColor = if (manualMaskEnabled) Midnight else White)
                ) { Text(if (manualMaskEnabled) "MANUAL MASK · ON" else "TURN ON MANUAL MASK") }
                if (manualMaskEnabled) {
                    Text("MASK CENTRE LEFT / RIGHT · ${(maskCenterX * 100).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = maskCenterX, onValueChange = { maskCenterX = it; exported = null }, valueRange = 0.05f..0.95f)
                    Text("MASK CENTRE TOP / BOTTOM · ${(maskCenterY * 100).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = maskCenterY, onValueChange = { maskCenterY = it; exported = null }, valueRange = 0.05f..0.95f)
                    Text("MASK WIDTH · ${(maskRadiusX * 200).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = maskRadiusX, onValueChange = { maskRadiusX = it; exported = null }, valueRange = 0.05f..0.45f)
                    Text("MASK HEIGHT · ${(maskRadiusY * 200).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = maskRadiusY, onValueChange = { maskRadiusY = it; exported = null }, valueRange = 0.05f..0.48f)
                    Text("EDGE FEATHER · ${(maskFeather * 100).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = maskFeather, onValueChange = { maskFeather = it; exported = null }, valueRange = 0f..0.25f)
                    Text("SUBJECT SIZE · ${(subjectScale * 100).toInt()}%", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = subjectScale, onValueChange = { subjectScale = it; exported = null }, valueRange = 0.25f..4f)
                    Text("SUBJECT ROTATION · ${subjectRotation.toInt()}°", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = subjectRotation, onValueChange = { subjectRotation = it; exported = null }, valueRange = -180f..180f)
                    Text(replacementBackground?.lastPathSegment ?: "Choose a replacement background to place behind the masked subject.", color = if (replacementBackground == null) Gold else Mint, fontSize = 10.sp)
                    Button(onClick = { replacementBackgroundPicker.launch(arrayOf("image/*", "video/*")) }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)) { Text("CHOOSE BACKGROUND") }
                }
            }
        }
        }
        Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MANUAL SHAPE WARP", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Add up to eight soft control points to reshape separate areas of the picture. Select a point, then adjust its position, movement and influence. This is manual GPU graphics, not automatic body detection.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                Button(
                    onClick = { meshWarpEnabled = !meshWarpEnabled; exported = null },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (meshWarpEnabled) Mint else Midnight,
                        contentColor = if (meshWarpEnabled) Midnight else White
                    )
                ) { Text(if (meshWarpEnabled) "SHAPE WARP · ON" else "ENABLE SHAPE WARP") }
                if (meshWarpEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                if (meshWarpPins.size < StudioMeshWarpPlanner.MAX_PINS) {
                                    val next = meshWarpPins.size
                                    meshWarpPins.add(StudioMeshWarpPin("manual-shape-warp-${UUID.randomUUID()}", 0.5f, 0.5f, 0f, 0f, 0.18f))
                                    meshWarpKeyframes.value = emptyMap()
                                    selectedMeshWarpPinIndex = next
                                    exported = null
                                }
                            },
                            enabled = meshWarpPins.size < StudioMeshWarpPlanner.MAX_PINS,
                            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)
                        ) { Text("ADD POINT") }
                        Button(
                            onClick = {
                                if (meshWarpPins.size > 1) {
                                    meshWarpPins.removeAt(selectedMeshWarpPinIndex)
                                    meshWarpKeyframes.value = emptyMap()
                                    selectedMeshWarpPinIndex = (selectedMeshWarpPinIndex - 1).coerceAtLeast(0)
                                    exported = null
                                }
                            },
                            enabled = meshWarpPins.size > 1,
                            colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = White)
                        ) { Text("REMOVE") }
                    }
                    Text("CONTROL POINTS · ${meshWarpPins.size}/${StudioMeshWarpPlanner.MAX_PINS}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        meshWarpPins.forEachIndexed { index, pin ->
                            Button(
                                onClick = { selectedMeshWarpPinIndex = index },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selectedMeshWarpPinIndex == index) Mint else Midnight,
                                    contentColor = if (selectedMeshWarpPinIndex == index) Midnight else White
                                )
                            ) { Text("POINT ${index + 1}") }
                        }
                    }
                    Text("POINT ${selectedMeshWarpPinIndex + 1} · LEFT / RIGHT · ${(selectedMeshWarpPin.centerX * 100).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = selectedMeshWarpPin.centerX, onValueChange = { value -> meshWarpPins[selectedMeshWarpPinIndex] = selectedMeshWarpPin.copy(centerX = value); exported = null }, valueRange = 0f..1f)
                    Text("TOP / BOTTOM · ${(selectedMeshWarpPin.centerY * 100).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = selectedMeshWarpPin.centerY, onValueChange = { value -> meshWarpPins[selectedMeshWarpPinIndex] = selectedMeshWarpPin.copy(centerY = value); exported = null }, valueRange = 0f..1f)
                    Text("HORIZONTAL SHAPE CHANGE · ${(selectedMeshWarpPin.offsetX * 100).toInt()}%", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = selectedMeshWarpPin.offsetX, onValueChange = { value -> meshWarpPins[selectedMeshWarpPinIndex] = selectedMeshWarpPin.copy(offsetX = value); exported = null }, valueRange = -0.25f..0.25f)
                    Text("VERTICAL SHAPE CHANGE · ${(selectedMeshWarpPin.offsetY * 100).toInt()}%", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = selectedMeshWarpPin.offsetY, onValueChange = { value -> meshWarpPins[selectedMeshWarpPinIndex] = selectedMeshWarpPin.copy(offsetY = value); exported = null }, valueRange = -0.25f..0.25f)
                    Text("INFLUENCE SIZE · ${(selectedMeshWarpPin.radius * 100).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = selectedMeshWarpPin.radius, onValueChange = { value -> meshWarpPins[selectedMeshWarpPinIndex] = selectedMeshWarpPin.copy(radius = value); exported = null }, valueRange = 0.01f..0.5f)
                    Text("Each point changes only its nearby area. Add points for separate areas; no automatic person detection is used.", color = Muted, fontSize = 9.sp)
                    Text("ANIMATION KEYFRAMES · SAVE THE CURRENT SHAPE AT DIFFERENT TIMES", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        clips.forEachIndexed { index, clip ->
                            Button(
                                onClick = { meshWarpKeyframeClipIndex = index; meshWarpKeyframeTimeMs = 0f },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (meshWarpKeyframeClipIndex == index) Mint else Midnight,
                                    contentColor = if (meshWarpKeyframeClipIndex == index) Midnight else White
                                )
                            ) { Text("CLIP ${index + 1}") }
                        }
                    }
                    val keyframeDuration = clips.getOrNull(meshWarpKeyframeClipIndex)?.timelineDurationMs?.coerceAtLeast(1L) ?: 1L
                    Text("KEYFRAME TIME · ${meshWarpKeyframeTimeMs.toLong()} ms", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(
                        value = meshWarpKeyframeTimeMs.coerceIn(0f, keyframeDuration.toFloat()),
                        onValueChange = { meshWarpKeyframeTimeMs = it },
                        valueRange = 0f..keyframeDuration.toFloat()
                    )
                    val clipKeyframes = meshWarpKeyframes.value[meshWarpKeyframeClipIndex].orEmpty()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                val frame = StudioMeshWarpKeyframe(meshWarpKeyframeTimeMs.toLong().coerceIn(0L, keyframeDuration), meshWarpPins.toList())
                                val updated = (clipKeyframes.filterNot { it.timeMs == frame.timeMs } + frame).sortedBy { it.timeMs }
                                if (updated.size <= StudioMeshWarpKeyframePlanner.MAX_KEYFRAMES &&
                                    StudioMeshWarpKeyframePlanner.validate(meshWarpPins.toList(), updated).isEmpty()) {
                                    meshWarpKeyframes.value = meshWarpKeyframes.value + (meshWarpKeyframeClipIndex to updated)
                                    exported = null
                                }
                            },
                            enabled = clips.getOrNull(meshWarpKeyframeClipIndex) != null && (clipKeyframes.size < StudioMeshWarpKeyframePlanner.MAX_KEYFRAMES ||
                                clipKeyframes.any { it.timeMs == meshWarpKeyframeTimeMs.toLong() }),
                            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)
                        ) { Text("SAVE KEYFRAME") }
                        Button(
                            onClick = {
                                val updated = clipKeyframes.filterNot { it.timeMs == meshWarpKeyframeTimeMs.toLong() }
                                meshWarpKeyframes.value = if (updated.isEmpty()) meshWarpKeyframes.value - meshWarpKeyframeClipIndex
                                    else meshWarpKeyframes.value + (meshWarpKeyframeClipIndex to updated)
                                exported = null
                            },
                            enabled = clipKeyframes.any { it.timeMs == meshWarpKeyframeTimeMs.toLong() },
                            colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = White)
                        ) { Text("REMOVE KEY") }
                    }
                    Text("${clipKeyframes.size}/${StudioMeshWarpKeyframePlanner.MAX_KEYFRAMES} keys for this clip. Changing the number of control points clears keys so animation data stays compatible.", color = Muted, fontSize = 9.sp)
                    Button(
                        onClick = {
                            val clipIndex = meshWarpKeyframeClipIndex
                            val clip = clips.getOrNull(clipIndex)
                            val selectedPin = selectedMeshWarpPin
                            val basePins = meshWarpPins.toList()
                            when {
                                clip == null -> motionTrackingMessage = "Choose a video clip first."
                                clip.isImage -> motionTrackingMessage = "Motion tracking needs a video clip, not a still photo."
                                clip.playbackSpeed != 1f -> motionTrackingMessage = "Set this clip to normal speed before tracking its movement."
                                else -> exportScope.launch {
                                    motionTrackingBusy = true
                                    motionTrackingMessage = "Reading small video frames on this phone…"
                                    try {
                                        val generated = withContext(Dispatchers.IO) {
                                            val sampled = StudioMotionTrackFrameSampler.sample(
                                                context, clip.uri, clip.inMs, clip.outMs
                                            )
                                            val track = StudioTemplateMotionTracker.track(
                                                frames = sampled.frames,
                                                startX = selectedPin.centerX,
                                                startY = selectedPin.centerY,
                                                patchRadius = 4,
                                                searchRadius = 32,
                                                minimumConfidence = 0.72f
                                            )
                                            StudioMotionTrackKeyframeBridge.createKeyframes(
                                                basePins = basePins,
                                                trackedPinId = selectedPin.id,
                                                track = track,
                                                frameIntervalMs = sampled.frameIntervalMs
                                            )
                                        }
                                        val updated = (meshWarpKeyframes.value[clipIndex].orEmpty()
                                            .filterNot { existing -> generated.any { it.timeMs == existing.timeMs } } + generated)
                                            .sortedBy { it.timeMs }
                                        require(updated.size <= StudioMeshWarpKeyframePlanner.MAX_KEYFRAMES) {
                                            "This clip already has too many saved shape keyframes. Remove some old keys and try again."
                                        }
                                        val errors = StudioMeshWarpKeyframePlanner.validate(basePins, updated)
                                        require(errors.isEmpty()) { errors.joinToString(" ") }
                                        meshWarpKeyframes.value = meshWarpKeyframes.value + (clipIndex to updated)
                                        motionTrackingMessage = "Done. Added ${generated.size} movement keys to clip ${clipIndex + 1}. Check the result and adjust it if needed."
                                        exported = null
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (error: Exception) {
                                        motionTrackingMessage = error.message ?: "Motion tracking could not finish. Try a clearer or shorter video section."
                                    } finally {
                                        motionTrackingBusy = false
                                    }
                                }
                            }
                        },
                        enabled = !motionTrackingBusy && clips.getOrNull(meshWarpKeyframeClipIndex)?.let {
                            !it.isImage && it.playbackSpeed == 1f
                        } == true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (motionTrackingBusy) Midnight else Mint,
                            contentColor = if (motionTrackingBusy) Muted else Midnight
                        )
                    ) {
                        Text(if (motionTrackingBusy) "TRACKING…" else "TRACK THIS POINT")
                    }
                    Text(
                        "Follows the selected point through this trimmed video section. Works offline, without AI. For now, use normal-speed clips up to 2 minutes 7 seconds.",
                        color = Muted, fontSize = 9.sp, lineHeight = 14.sp
                    )
                    Text(motionTrackingMessage, color = if (motionTrackingBusy) Gold else Mint, fontSize = 10.sp, lineHeight = 15.sp)

                }
            }
        }
        }
        if (selectedEditorSection == "Text") {
        Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Titles and captions", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Add a title, subtitle or creator tag. It appears in both the live preview and the exported clips.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                androidx.compose.material3.OutlinedTextField(
                    value = textOverlay.text,
                    onValueChange = { textOverlay = textOverlay.copy(text = it.take(80)); exported = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Type your video text") },
                    singleLine = true
                )
                Text("TEXT COLOUR", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf(
                        "WHITE" to 0xFFFFFFFF.toInt(),
                        "GOLD" to 0xFFFFD166.toInt(),
                        "MINT" to 0xFF67E8C5.toInt()
                    ).forEach { (label, color) ->
                        Button(onClick = { textOverlay = textOverlay.copy(colorArgb = color); exported = null },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (textOverlay.colorArgb == color) Mint else Midnight,
                                contentColor = if (textOverlay.colorArgb == color) Midnight else White
                            )) { Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                Text("PLACEMENT", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("TOP", "CENTRE", "BOTTOM").forEachIndexed { index, label ->
                        Button(onClick = { textOverlay = textOverlay.copy(verticalPosition = index); exported = null },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (textOverlay.verticalPosition == index) Mint else Midnight,
                                contentColor = if (textOverlay.verticalPosition == index) Midnight else White
                            )) { Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                if (textOverlay.text.isNotBlank()) {
                    Button(onClick = { textOverlay = StudioVideoTextOverlay(); exported = null },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) {
                        Text("REMOVE TEXT OVERLAY")
                    }
                }
            }
        }
        if (advancedTools || captionLayers.isNotEmpty()) {
        Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Captions that appear at the right moment", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("${captionLayers.size}/4", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Text("Build captions that appear only during selected moments of a clip. Each layer has its own clip, in/out timing, colour and screen position.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                if (clips.isEmpty()) Text("Add video clips first to create timed captions.", color = Muted, fontSize = 10.sp)
                captionLayers.forEachIndexed { layerIndex, layer ->
                    val selectedClip = clips.getOrNull(layer.clipIndex)
                    val layerDuration = selectedClip?.let { it.timelineDurationMs.coerceAtLeast(250L) } ?: 2_000L
                    Surface(color = Midnight, shape = RoundedCornerShape(13.dp)) {
                        Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("LAYER ${layerIndex + 1}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text("REMOVE", color = Gold, fontSize = 9.sp, modifier = Modifier.clickable { captionLayers.removeAt(layerIndex); exported = null }.padding(4.dp))
                            }
                            androidx.compose.material3.OutlinedTextField(
                                value = layer.text,
                                onValueChange = { captionLayers[layerIndex] = layer.copy(text = it.take(120)); exported = null },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Caption text") },
                                singleLine = false,
                                maxLines = 2
                            )
                            Text("APPLY TO CLIP", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                clips.forEachIndexed { clipIndex, clip ->
                                    Button(onClick = {
                                        val duration = clip.timelineDurationMs.coerceAtLeast(250L)
                                        captionLayers[layerIndex] = layer.copy(clipIndex = clipIndex, startMs = 0L, endMs = minOf(2_000L, duration))
                                        exported = null
                                    }, modifier = Modifier.weight(1f),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = if (layer.clipIndex == clipIndex) Mint else Panel, contentColor = if (layer.clipIndex == clipIndex) Midnight else White)) {
                                        Text("CLIP ${clipIndex + 1}", fontSize = 8.sp)
                                    }
                                }
                            }
                            Text("IN · ${formatStudioTimelineTime(layer.startMs)}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Slider(value = layer.startMs.toFloat().coerceIn(0f, (layerDuration - 250L).coerceAtLeast(0L).toFloat()),
                                onValueChange = { value ->
                                    captionLayers[layerIndex] = layer.copy(startMs = value.toLong().coerceAtMost(layer.endMs - 250L))
                                    exported = null
                                }, valueRange = 0f..(layerDuration - 250L).coerceAtLeast(0L).toFloat())
                            Text("OUT · ${formatStudioTimelineTime(layer.endMs)}", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Slider(value = layer.endMs.toFloat().coerceIn((layer.startMs + 250L).toFloat(), layerDuration.toFloat()),
                                onValueChange = { value ->
                                    captionLayers[layerIndex] = layer.copy(endMs = value.toLong().coerceAtLeast(layer.startMs + 250L).coerceAtMost(layerDuration))
                                    exported = null
                                }, valueRange = (layer.startMs + 250L).coerceAtMost(layerDuration).toFloat()..layerDuration.toFloat())
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf("WHITE" to 0xFFFFFFFF.toInt(), "GOLD" to 0xFFFFD166.toInt(), "MINT" to 0xFF67E8C5.toInt()).forEach { (label, color) ->
                                    Button(onClick = { captionLayers[layerIndex] = layer.copy(colorArgb = color); exported = null },
                                        modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(2.dp, 6.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = if (layer.colorArgb == color) Mint else Panel, contentColor = if (layer.colorArgb == color) Midnight else White)) {
                                        Text(label, fontSize = 8.sp)
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf("TOP", "CENTRE", "BOTTOM").forEachIndexed { position, label ->
                                    Button(onClick = { captionLayers[layerIndex] = layer.copy(verticalPosition = position); exported = null },
                                        modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(2.dp, 6.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = if (layer.verticalPosition == position) Mint else Panel, contentColor = if (layer.verticalPosition == position) Midnight else White)) {
                                        Text(label, fontSize = 8.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                Button(onClick = {
                    if (clips.isNotEmpty() && captionLayers.size < 4) {
                        val firstDuration = clips.first().timelineDurationMs.coerceAtLeast(250L)
                        captionLayers.add(StudioVideoCaptionLayer(System.currentTimeMillis().toString(), "", 0, 0L, minOf(2_000L, firstDuration)))
                        exported = null
                    }
                }, enabled = clips.isNotEmpty() && captionLayers.size < 4, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)) {
                    Text("＋ ADD CAPTION LAYER")
                }
            }
        }
        }

        }
        if (selectedEditorSection == "Effects") {
        if (remembered3DModelUri != null && compositionPreviewFailed) {
            Surface(color = Panel, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("FULL 3D PREVIEW NOT AVAILABLE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "This view is showing the regular clips only. It does not show the 3D characters, opacity, masks or blend modes. Your saved 3D scene and export settings have not been removed. Reopen this movie to try the full preview again.",
                        color = Muted, fontSize = 10.sp, lineHeight = 15.sp
                    )
                }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("How clips change from one to the next", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Choose a clean cut, fade through black, or a real overlapping crossfade. Crossfade blends the outgoing and incoming pictures and fades their original clip audio.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(StudioVideoTransitionStyle.CUT, StudioVideoTransitionStyle.FADE_TO_BLACK, StudioVideoTransitionStyle.CROSSFADE).forEach { style ->
                        Button(onClick = { transitionStyle = style; exported = null }, modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (transitionStyle == style) Mint else Midnight,
                                contentColor = if (transitionStyle == style) Midnight else White
                            )) {
                            Text(when (style) {
                                StudioVideoTransitionStyle.CUT -> "CLEAN CUT"
                                StudioVideoTransitionStyle.FADE_TO_BLACK -> "FADE TO BLACK"
                                StudioVideoTransitionStyle.CROSSFADE -> "CROSSFADE"
                            }, fontSize = 9.sp)
                        }
                    }
                }
                if (transitionStyle == StudioVideoTransitionStyle.FADE_TO_BLACK || transitionStyle == StudioVideoTransitionStyle.CROSSFADE) {
                    Text("TRANSITION LENGTH · ${transitionDurationMs} ms", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Slider(value = transitionDurationMs.toFloat(), onValueChange = { transitionDurationMs = it.toInt(); exported = null }, valueRange = 200f..1_000f, steps = 7)
                    Text("The fade is applied to the outgoing and incoming edges of each middle clip. Very short clips automatically shorten the fade to fit.", color = Muted, fontSize = 9.sp, lineHeight = 14.sp)
                }
            }
        }

        if (advancedTools || selectedParticlePreset != null) {
        Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Fire, smoke, sparks and light effects", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Add a ready-made fire, smoke, explosion, sparks or lightning effect. It follows the clip timeline and is included in preview and export.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                val particleOptions = listOf(
                    null to "OFF",
                    StudioParticlePreset.FIRE to "FIRE",
                    StudioParticlePreset.SMOKE to "SMOKE",
                    StudioParticlePreset.EXPLOSION to "EXPLOSION",
                    StudioParticlePreset.SPARKS to "SPARKS",
                    StudioParticlePreset.LIGHTNING to "LIGHTNING"
                )
                particleOptions.chunked(3).forEach { options ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        options.forEach { (preset, label) ->
                            Button(onClick = { selectedParticlePreset = preset; exported = null },
                                modifier = Modifier.weight(1f),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(2.dp, 7.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selectedParticlePreset == preset) Mint else Midnight,
                                    contentColor = if (selectedParticlePreset == preset) Midnight else White
                                )) {
                                Text(label, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Text(selectedParticlePreset?.let { "ACTIVE · ${it.name.lowercase().replace('_', ' ')}" } ?: "NO PARTICLE EFFECT SELECTED",
                    color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        }
        }
        if (selectedEditorSection == "Clips") {
        clips.getOrNull(selectedTimelineClipIndex)?.let { focusedClip ->
            Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("SELECTED CLIP · ${selectedTimelineClipIndex + 1}", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(focusedClip.name, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        Text(formatStudioTimelineTime(focusedClip.timelineDurationMs), color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = {
                            val index = selectedTimelineClipIndex
                            if (index > 0 && !videoTrackLocked) {
                                val item = clips.removeAt(index); clips.add(index - 1, item)
                                captionLayers.toList().let { moved -> captionLayers.clear(); captionLayers.addAll(remapStudioCaptionLayersForClipMove(moved, index, index - 1)) }
                                meshWarpKeyframes.value = StudioTimelineKeyframeRemapper.move(meshWarpKeyframes.value, index, index - 1)
                                selectedTimelineClipIndex = index - 1
                                exported = null
                            }
                        }, modifier = Modifier.weight(1f), enabled = selectedTimelineClipIndex > 0 && !videoTrackLocked,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)
                        ) { Text("Move left", fontSize = 9.sp) }
                        Button(onClick = {
                            val index = selectedTimelineClipIndex
                            if (index < clips.lastIndex && !videoTrackLocked) {
                                val item = clips.removeAt(index); clips.add(index + 1, item)
                                captionLayers.toList().let { moved -> captionLayers.clear(); captionLayers.addAll(remapStudioCaptionLayersForClipMove(moved, index, index + 1)) }
                                meshWarpKeyframes.value = StudioTimelineKeyframeRemapper.move(meshWarpKeyframes.value, index, index + 1)
                                selectedTimelineClipIndex = index + 1
                                exported = null
                            }
                        }, modifier = Modifier.weight(1f), enabled = selectedTimelineClipIndex < clips.lastIndex && !videoTrackLocked,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)
                        ) { Text("Move right", fontSize = 9.sp) }
                        Button(onClick = {
                            val index = selectedTimelineClipIndex
                            val clip = clips.getOrNull(index)
                            if (clip != null && !videoTrackLocked && clips.size < 12) {
                                clips.add(index + 1, clip.copy())
                                captionLayers.toList().let { copied -> captionLayers.clear(); captionLayers.addAll(duplicateStudioCaptionLayersForClip(copied, index)) }
                                meshWarpKeyframes.value = StudioTimelineKeyframeRemapper.duplicate(meshWarpKeyframes.value, index)
                                selectedTimelineClipIndex = index + 1
                                exported = null
                            }
                        }, modifier = Modifier.weight(1f), enabled = !videoTrackLocked && clips.size < 12,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)
                        ) { Text("Duplicate", fontSize = 9.sp) }
                    }
                    val selectedClipStartMs = clips.take(selectedTimelineClipIndex).sumOf { it.timelineDurationMs }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = {
                            val index = selectedTimelineClipIndex
                            val clip = clips.getOrNull(index)
                            val splitSourceMs = StudioPlayheadSplitPlanner.sourceSplitTimeMs(
                                selectedClipStartMs, previewTimelinePositionMs,
                                focusedClip.inMs, focusedClip.outMs, focusedClip.playbackSpeed
                            )
                            if (clip != null && splitSourceMs != null && !videoTrackLocked &&
                                clips.size < 12 && transitionStyle == StudioVideoTransitionStyle.CUT) {
                                val splitSourceOffsetMs = splitSourceMs - focusedClip.inMs
                                val splitTimelineOffsetMs = previewTimelinePositionMs - selectedClipStartMs
                                clips[index] = clip.copy(outMs = splitSourceMs)
                                clips.add(index + 1, clip.copy(inMs = splitSourceMs))
                                captionLayers.toList().let { split -> captionLayers.clear(); captionLayers.addAll(splitStudioCaptionLayersForClip(split, index, splitTimelineOffsetMs)) }
                                meshWarpKeyframes.value = StudioTimelineKeyframeRemapper.split(meshWarpKeyframes.value, index, splitSourceOffsetMs)
                                if (meshWarpKeyframeClipIndex > index) meshWarpKeyframeClipIndex++
                                selectedTimelineClipIndex = index + 1
                                exported = null
                                message = "Clip split at the playhead."
                            }
                        }, modifier = Modifier.weight(1f),
                            enabled = !videoTrackLocked && clips.size < 12 &&
                                transitionStyle == StudioVideoTransitionStyle.CUT &&
                                StudioPlayheadSplitPlanner.sourceSplitTimeMs(
                                    selectedClipStartMs, previewTimelinePositionMs,
                                    focusedClip.inMs, focusedClip.outMs, focusedClip.playbackSpeed
                                ) != null,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)
                        ) { Text("Split at playhead", fontSize = 9.sp) }
                        Button(onClick = {
                            val index = selectedTimelineClipIndex
                            if (index in clips.indices && !videoTrackLocked) {
                                clips.removeAt(index)
                                captionLayers.toList().let { remaining -> captionLayers.clear(); captionLayers.addAll(removeStudioCaptionLayersForClip(remaining, index)) }
                                meshWarpKeyframes.value = StudioTimelineKeyframeRemapper.remove(meshWarpKeyframes.value, index)
                                selectedTimelineClipIndex = (index - 1).coerceAtLeast(0).coerceAtMost((clips.size - 1).coerceAtLeast(0))
                                exported = null
                            }
                        }, modifier = Modifier.weight(1f), enabled = !videoTrackLocked,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)
                        ) { Text("Remove clip", fontSize = 9.sp) }
                    }
                    Text(
                        if (transitionStyle != StudioVideoTransitionStyle.CUT) "For a precise split, choose Clean cut in Transitions first."
                        else "Move the playhead to where you want the cut. Split becomes available when there is enough clip on both sides.",
                        color = Muted, fontSize = 9.sp, lineHeight = 13.sp
                    )
                }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Your movie clips", color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("${clips.size} of 12 clips", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                if (clips.isEmpty()) Text("No clips yet. Choose two or more videos to begin a sequence.", color = Muted, fontSize = 12.sp)
                clips.forEachIndexed { index, clip ->
                    Surface(color = Midnight, shape = RoundedCornerShape(13.dp)) {
                        Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text("${index + 1}. ${clip.name}", color = White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                    if (clip.isFreezeFrame) Text("FREEZE FRAME · STILL IMAGE", color = Mint, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                    Text("${formatStudioTimelineTime(clip.timelineDurationMs)} selected / ${formatStudioTimelineTime(clip.durationMs)} source", color = Mint, fontSize = 9.sp)
                                }
                                Text("↑", color = Mint, modifier = Modifier.clickable(enabled = index > 0 && !videoTrackLocked) {
                                    val item = clips.removeAt(index); clips.add(index - 1, item)
                                    val remapped = remapStudioCaptionLayersForClipMove(captionLayers.toList(), index, index - 1)
                                    captionLayers.clear(); captionLayers.addAll(remapped)
                                    meshWarpKeyframes.value = StudioTimelineKeyframeRemapper.move(meshWarpKeyframes.value, index, index - 1)
                                    if (meshWarpKeyframeClipIndex == index) meshWarpKeyframeClipIndex = index - 1 else if (meshWarpKeyframeClipIndex in (index - 1) until index) meshWarpKeyframeClipIndex++
                                    exported = null
                                }.padding(5.dp))
                                Text("↓", color = Mint, modifier = Modifier.clickable(enabled = index < clips.lastIndex && !videoTrackLocked) {
                                    val item = clips.removeAt(index); clips.add(index + 1, item)
                                    val remapped = remapStudioCaptionLayersForClipMove(captionLayers.toList(), index, index + 1)
                                    captionLayers.clear(); captionLayers.addAll(remapped)
                                    meshWarpKeyframes.value = StudioTimelineKeyframeRemapper.move(meshWarpKeyframes.value, index, index + 1)
                                    if (meshWarpKeyframeClipIndex == index) meshWarpKeyframeClipIndex = index + 1 else if (meshWarpKeyframeClipIndex == index + 1) meshWarpKeyframeClipIndex = index
                                    exported = null
                                }.padding(5.dp))
                                Text("COPY", color = if (!videoTrackLocked && clips.size < 12) Mint else Muted,
                                    fontSize = 8.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable(enabled = !videoTrackLocked && clips.size < 12) {
                                        clips.add(index + 1, clip.copy())
                                        val remapped = duplicateStudioCaptionLayersForClip(captionLayers.toList(), index)
                                        captionLayers.clear(); captionLayers.addAll(remapped)
                                        val currentKeyframes = meshWarpKeyframes.value
                                        meshWarpKeyframes.value = StudioTimelineKeyframeRemapper.duplicate(currentKeyframes, index)
                                        if (meshWarpKeyframeClipIndex > index) meshWarpKeyframeClipIndex++
                                        exported = null
                                    }.padding(5.dp))
                                Text("×", color = if (videoTrackLocked) Muted else Gold, modifier = Modifier.clickable(enabled = !videoTrackLocked) {
                                    clips.removeAt(index)
                                    val remapped = removeStudioCaptionLayersForClip(captionLayers.toList(), index)
                                    captionLayers.clear(); captionLayers.addAll(remapped)
                                    meshWarpKeyframes.value = StudioTimelineKeyframeRemapper.remove(meshWarpKeyframes.value, index)
                                    meshWarpKeyframeClipIndex = when { meshWarpKeyframeClipIndex > index -> meshWarpKeyframeClipIndex - 1; meshWarpKeyframeClipIndex == index -> (index).coerceAtMost((clips.size - 1).coerceAtLeast(0)); else -> meshWarpKeyframeClipIndex }
                                    exported = null
                                }.padding(5.dp))
                            }
                            if (clip.uri.toString() in unavailableClipUris) {
                                Text("SOURCE NOT AVAILABLE · Your saved edit is safe. Choose the original video or photo again to reconnect it.",
                                    color = Gold, fontSize = 9.sp, lineHeight = 13.sp)
                                Button(
                                    onClick = { pendingRelinkClipIndex = index; relinkClipPicker.launch(arrayOf(if (clip.isImage) "image/*" else "video/*")) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
                                ) { Text("FIND THIS ${if (clip.isImage) "PHOTO" else "VIDEO"} AGAIN", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                            }
                            Text("Move the playhead inside this clip, then use Split at playhead above.", color = Muted, fontSize = 8.sp, lineHeight = 12.sp)

                            if (!clip.isImage) {
                                Text("CLIP SPEED · " + "%.2f".format(clip.playbackSpeed) + "×", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Slider(
                                    value = clip.playbackSpeed,
                                    onValueChange = { value ->
                                        clips[index] = clip.copy(playbackSpeed = value.coerceIn(0.25f, 4f))
                                        exported = null
                                    },
                                    valueRange = 0.25f..4f,
                                    steps = 14,
                                    enabled = !videoTrackLocked
                                )
                                Button(
                                    onClick = {
                                        val sourcePositionMs = StudioFreezeFramePlanner.sourcePositionMs(
                                            clips.map { saved -> StudioVideoClipState(
                                                saved.uri.toString(), saved.name, saved.durationMs, saved.inMs, saved.outMs,
                                                saved.isImage, saved.playbackSpeed, saved.isFreezeFrame
                                            ) },
                                            index,
                                            previewTimelinePositionMs,
                                            crossfadeOverlapMs = if (transitionStyle == StudioVideoTransitionStyle.CROSSFADE && !compositionPreviewFailed) transitionDurationMs else 0
                                        )
                                        if (sourcePositionMs == null) {
                                            message = "NeaRer could not find a video frame to capture from this clip."
                                        } else {
                                            freezingClipIndex = index
                                            val selectedClip = clip
                                            exportScope.launch {
                                                val captured = runCatching {
                                                    withContext(Dispatchers.IO) {
                                                        val retriever = MediaMetadataRetriever()
                                                        try {
                                                            retriever.setDataSource(context, selectedClip.uri)
                                                            val sourceWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                                                            val sourceHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                                                            check(StudioFreezeFramePlanner.isSafeDimensions(sourceWidth, sourceHeight)) {
                                                                "NeaRer could not verify that this frame fits safely on this phone."
                                                            }
                                                            val frame = retriever.getFrameAtTime(
                                                                sourcePositionMs * 1_000L,
                                                                MediaMetadataRetriever.OPTION_CLOSEST
                                                            ) ?: error("This video frame could not be decoded.")
                                                            try {
                                                                check(StudioFreezeFramePlanner.isSafeAllocation(frame.allocationByteCount)) {
                                                                    "This frame is too large to save safely on this phone."
                                                                }
                                                                val directory = File(context.filesDir, "studio-exports/freeze-frames")
                                                                check(directory.isDirectory || directory.mkdirs()) {
                                                                    "NeaRer could not prepare storage for the still frame."
                                                                }
                                                                val destination = File(directory, "freeze-frame-${UUID.randomUUID()}.png")
                                                                val temporary = File.createTempFile("freeze-frame-", ".tmp", directory)
                                                                try {
                                                                    FileOutputStream(temporary).use { output ->
                                                                        check(frame.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                                                                            "NeaRer could not encode the still frame."
                                                                        }
                                                                        output.fd.sync()
                                                                    }
                                                                    StudioAtomicFilePublisher.publishPrepared(temporary, destination)
                                                                    check(destination.isFile && destination.length() > 0L) {
                                                                        "NeaRer could not finish saving the still frame."
                                                                    }
                                                                    destination
                                                                } finally {
                                                                    if (temporary.exists()) temporary.delete()
                                                                }
                                                            } finally {
                                                                frame.recycle()
                                                            }
                                                        } finally {
                                                            runCatching { retriever.release() }
                                                        }
                                                    }
                                                }
                                                captured.onSuccess { file ->
                                                    if (clips.size < 12) {
                                                        clips.add(
                                                            StudioVideoClip(
                                                                Uri.fromFile(file), "Freeze frame · ${selectedClip.name}",
                                                                30_000L, outMs = 3_000L, isImage = true, isFreezeFrame = true
                                                            )
                                                        )
                                                        exported = null
                                                        message = "Freeze frame added to the end of your movie. Use the arrows to move it into place and the sliders to set its length."
                                                    } else {
                                                        file.delete()
                                                        message = "Your movie already has the maximum of 12 clips. Remove one before adding a freeze frame."
                                                    }
                                                }.onFailure { error ->
                                                    message = error.message ?: "NeaRer could not create that freeze frame."
                                                }
                                                freezingClipIndex = null
                                            }
                                        }
                                    },
                                    enabled = !videoTrackLocked && !exporting && clips.size < 12 && freezingClipIndex == null && clip.uri.toString() !in unavailableClipUris,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)
                                ) {
                                    Text(
                                        if (freezingClipIndex == index) "CAPTURING FRAME…" else "CREATE FREEZE FRAME",
                                        fontWeight = FontWeight.Bold, fontSize = 10.sp
                                    )
                                }
                                Text("Uses the playhead if it is on this clip; otherwise it captures the middle.", color = Muted, fontSize = 8.sp)
                            }
                            Text("TRIM THIS CLIP", color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("Choose where this clip starts and ends. Your original video stays unchanged.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                            Text("START · ${formatStudioTimelineTime(clip.inMs)}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Slider(value = clip.inMs.toFloat(), onValueChange = { value ->
                                clips[index] = clip.copy(inMs = value.toLong().coerceAtMost(clip.outMs - 500L)); exported = null
                            }, valueRange = 0f..(clip.durationMs - 500L).coerceAtLeast(0L).toFloat(), enabled = !videoTrackLocked)
                            Text("END · ${formatStudioTimelineTime(clip.outMs)}", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Slider(value = clip.outMs.toFloat(), onValueChange = { value ->
                                clips[index] = clip.copy(outMs = value.toLong().coerceAtLeast(clip.inMs + 500L).coerceAtMost(clip.durationMs)); exported = null
                            }, valueRange = (clip.inMs + 500L).coerceAtMost(clip.durationMs).toFloat()..clip.durationMs.toFloat(), enabled = !videoTrackLocked)
                        }
                    }
                }
                Button(onClick = { videoPicker.launch(arrayOf("video/*")) }, enabled = clips.size < 12 && !videoTrackLocked, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)) {
                    Text("＋  Add videos", fontWeight = FontWeight.Bold)
                }
                Button(onClick = { photoPicker.launch(arrayOf("image/*")) }, enabled = clips.size < 12 && !videoTrackLocked, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) {
                    Text("＋  Add photos", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { additionalVideoPicker.launch(arrayOf("video/*")) },
                    enabled = !videoTrackLocked && multiTrackProject.tracks.count { it.kind == StudioTrackKind.VIDEO && it.id != "video-main" } < StudioMultiTrackVideoLanePlanner.MAX_SECONDARY_LANES,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)
                ) { Text("＋  Add an extra video row", fontWeight = FontWeight.Bold) }
                multiTrackProject.tracks.filter { it.kind == StudioTrackKind.VIDEO && it.id != "video-main" }.forEach { overlayTrack ->
                    val overlayItem = overlayTrack.items.singleOrNull()
                    Surface(color = Panel, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(overlayTrack.name, color = White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Extra video row · saved on this phone", color = Mint, fontSize = 9.sp)
                                }
                                Text("REMOVE", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        val updated = multiTrackProject.copy(tracks = multiTrackProject.tracks.filterNot { it.id == overlayTrack.id })
                                        multiTrackProject = updated
                                        exportScope.launch {
                                            if (!withContext(Dispatchers.IO) { multiTrackStore.write(updated) }) {
                                                message = "The extra video row could not be removed from the saved project."
                                            }
                                        }
                                        exported = null
                                    }.padding(6.dp))
                            }
                            if (overlayItem != null) {
                                val maxStart = maxOf(multiTrackProject.durationMs, overlayItem.timelineEndMs).coerceAtLeast(overlayItem.durationMs)
                                Text("START · ${formatStudioTimelineTime(overlayItem.timelineStartMs)}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Slider(
                                    value = overlayItem.timelineStartMs.toFloat(),
                                    onValueChange = { value ->
                                        val moved = overlayItem.copy(timelineStartMs = value.toLong().coerceAtLeast(0L))
                                        multiTrackProject = multiTrackProject.copy(
                                            tracks = multiTrackProject.tracks.map { track ->
                                                if (track.id == overlayTrack.id) track.copy(items = listOf(moved)) else track
                                            },
                                            durationMs = maxOf(multiTrackProject.durationMs, moved.timelineEndMs)
                                        )
                                        exported = null
                                    },
                                    onValueChangeFinished = {
                                        val snapshot = multiTrackProject
                                        exportScope.launch {
                                            if (!withContext(Dispatchers.IO) { multiTrackStore.write(snapshot) }) {
                                                message = "The extra video row position could not be saved."
                                            }
                                        }
                                    },
                                    valueRange = 0f..maxStart.coerceAtMost(86_400_000L).toFloat(),
                                    enabled = !videoTrackLocked
                                )
                                Text("TRIM START · ${formatStudioTimelineTime(overlayItem.sourceInMs)}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                if (overlayItem.sourceOutMs - overlayItem.sourceInMs >= 500L) {
                                    Slider(
                                        value = overlayItem.sourceInMs.toFloat(),
                                        onValueChange = { value ->
                                            val nextIn = value.toLong().coerceIn(0L, (overlayItem.sourceOutMs - 500L).coerceAtLeast(0L))
                                            val trimmed = overlayItem.copy(sourceInMs = nextIn)
                                            val updatedTracks = multiTrackProject.tracks.map { track ->
                                                if (track.id == overlayTrack.id) track.copy(items = listOf(trimmed)) else track
                                            }
                                            multiTrackProject = multiTrackProject.copy(
                                                tracks = updatedTracks,
                                                durationMs = updatedTracks.flatMap { it.items }
                                                    .maxOfOrNull { it.timelineEndMs } ?: 0L
                                            )
                                            exported = null
                                        },
                                        onValueChangeFinished = {
                                            val snapshot = multiTrackProject
                                            exportScope.launch {
                                                if (!withContext(Dispatchers.IO) { multiTrackStore.write(snapshot) }) {
                                                    message = "The trim adjustment could not be saved."
                                                }
                                            }
                                        },
                                        valueRange = 0f..(overlayItem.sourceOutMs - 500L).toFloat(),
                                        enabled = !videoTrackLocked
                                    )
                                } else {
                                    Text("This clip is shorter than the 500 ms minimum trim length, so its start cannot be moved.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                                }
                                Text("Use Trim start and Trim end to choose which part of this clip appears in your movie.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                                Text("TRIM END · ${formatStudioTimelineTime(overlayItem.sourceOutMs)}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                if (overlayItem.sourceOutMs - overlayItem.sourceInMs >= 500L) {
                                    Slider(
                                        value = overlayItem.sourceOutMs.toFloat(),
                                        onValueChange = { value ->
                                            val nextOut = value.toLong().coerceIn(
                                                (overlayItem.sourceInMs + 500L).coerceAtMost(overlayItem.durationMs),
                                                overlayItem.durationMs
                                            )
                                            val trimmed = overlayItem.copy(sourceOutMs = nextOut)
                                            val updatedTracks = multiTrackProject.tracks.map { track ->
                                                if (track.id == overlayTrack.id) track.copy(items = listOf(trimmed)) else track
                                            }
                                            multiTrackProject = multiTrackProject.copy(
                                                tracks = updatedTracks,
                                                durationMs = updatedTracks.flatMap { it.items }
                                                    .maxOfOrNull { it.timelineEndMs } ?: 0L
                                            )
                                            exported = null
                                        },
                                        onValueChangeFinished = {
                                            val snapshot = multiTrackProject
                                            exportScope.launch {
                                                if (!withContext(Dispatchers.IO) { multiTrackStore.write(snapshot) }) {
                                                    message = "The trim adjustment could not be saved."
                                                }
                                            }
                                        },
                                        valueRange = (overlayItem.sourceInMs + 500L)
                                            .coerceAtMost(overlayItem.durationMs).toFloat()..overlayItem.durationMs.toFloat(),
                                        enabled = !videoTrackLocked
                                    )
                                } else {
                                    Text("This clip is shorter than the 500 ms minimum trim length, so its ending cannot be moved.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                                }
                                Text("Move the start and end to keep only the part you want. At least half a second of footage stays in the clip.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                                Text("OPACITY · ${(overlayItem.opacity * 100).toInt()}%", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Slider(
                                    value = overlayItem.opacity,
                                    onValueChange = { value ->
                                        val changed = overlayItem.copy(opacity = value.coerceIn(0f, 1f))
                                        multiTrackProject = multiTrackProject.copy(tracks = multiTrackProject.tracks.map { track ->
                                            if (track.id == overlayTrack.id) track.copy(items = listOf(changed)) else track
                                        })
                                        exported = null
                                    },
                                    onValueChangeFinished = {
                                        val snapshot = multiTrackProject
                                        exportScope.launch {
                                            if (!withContext(Dispatchers.IO) { multiTrackStore.write(snapshot) }) {
                                                message = "The extra video row adjustment could not be saved."
                                            }
                                        }
                                    },
                                    valueRange = 0f..1f,
                                    enabled = !videoTrackLocked
                                )
                                Text("This extra row appears in the layered preview and finished-movie export. Check the preview before saving your movie.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                            } else {
                                Text("This row needs one video clip before it can be edited.", color = Muted, fontSize = 9.sp)
                            }
                        }
                    }
                }
                Button(
                    onClick = { photoMotionEnabled = !photoMotionEnabled; exported = null },
                    enabled = clips.any { it.isImage && !it.isFreezeFrame },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (photoMotionEnabled) Mint else Panel,
                        contentColor = if (photoMotionEnabled) Midnight else Gold
                    )
                ) {
                    Text(if (photoMotionEnabled) "GENTLE PHOTO MOTION · ON" else "ADD GENTLE PHOTO MOTION")
                }
            }
        }
        }
        if (selectedEditorSection == "Audio") {
        if (advancedTools || videoTrackLocked) {
        Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Separate sound and picture layers", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("${multiTrackProject.tracks.size} LANES", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Text("Your picture, music, words and visual adjustments are kept on separate editing lanes. Extra audio lanes play in sync during preview (up to eight simultaneous clips) and are all included in export.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                Button(
                    onClick = { additionalAudioPicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)
                ) { Text("＋ ADD ANOTHER AUDIO TRACK", fontWeight = FontWeight.Bold, fontSize = 10.sp) }
                multiTrackProject.tracks.forEach { track ->
                    Surface(color = Midnight, shape = RoundedCornerShape(11.dp)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(track.name, color = White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("${track.items.size} item(s)", color = Mint, fontSize = 9.sp)
                            }
                            if (track.kind == StudioTrackKind.AUDIO) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    if (track.id == "audio-music") {
                                        Text(if (musicMuted) "UNMUTE MUSIC" else "MUTE MUSIC", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable { musicMuted = !musicMuted }.padding(5.dp))
                                    } else {
                                        Text(if (track.muted) "UNMUTE LANE" else "MUTE LANE", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable {
                                                val updated = multiTrackProject.copy(tracks = multiTrackProject.tracks.map {
                                                    if (it.id == track.id) it.copy(muted = !it.muted) else it
                                                })
                                                multiTrackProject = updated
                                                exportScope.launch {
                                                    val saved = withContext(Dispatchers.IO) { multiTrackStore.write(updated) }
                                                    if (!saved) message = "The audio lane mute change could not be saved."
                                                }
                                                exported = null
                                            }.padding(5.dp))
                                    }
                                }
                            }
                            if (track.kind == StudioTrackKind.AUDIO && track.id != "audio-music") {
                                track.items.forEach { audioItem ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("POSITION · ${audioItem.timelineStartMs / 1_000L}s", color = Muted, fontSize = 9.sp)
                                        val movieLengthMs = if (transitionStyle == StudioVideoTransitionStyle.CROSSFADE) {
                                            (StudioCrossfadeCompositionPlanner.plan(clips.map { it.timelineDurationMs }, transitionDurationMs).durationUs / 1_000L).coerceAtLeast(1L)
                                        } else clips.sumOf { it.timelineDurationMs }.coerceAtLeast(1L)
                                        val maxStartMs = (movieLengthMs - audioItem.durationMs).coerceAtLeast(0L)
                                        Slider(
                                            value = audioItem.timelineStartMs.coerceIn(0L, maxStartMs).toFloat(),
                                            onValueChange = { position ->
                                                val updated = StudioMultiTrackEditor.moveItem(
                                                    multiTrackProject, track.id, audioItem.id, position.toLong()
                                                )
                                                if (updated != null) {
                                                    multiTrackProject = updated
                                                    exported = null
                                                }
                                            },
                                            onValueChangeFinished = {
                                                val snapshot = multiTrackProject
                                                exportScope.launch {
                                                    val saved = withContext(Dispatchers.IO) { multiTrackStore.write(snapshot) }
                                                    if (!saved) message = "The audio position change could not be saved."
                                                }
                                            },
                                            enabled = maxStartMs > 0L,
                                            valueRange = 0f..maxStartMs.coerceAtLeast(1L).toFloat()
                                        )
                                        Text("TRIM START · ${audioItem.sourceInMs / 1_000L}s", color = Muted, fontSize = 9.sp)
                                        Slider(
                                            value = audioItem.sourceInMs.toFloat(),
                                            onValueChange = { sourceIn ->
                                                val safeIn = sourceIn.toLong().coerceIn(0L, (audioItem.sourceOutMs - 1L).coerceAtLeast(0L))
                                                val updated = StudioMultiTrackEditor.trimItem(
                                                    multiTrackProject, track.id, audioItem.id, safeIn, audioItem.sourceOutMs
                                                )
                                                if (updated != null) { multiTrackProject = updated; exported = null }
                                            },
                                            onValueChangeFinished = {
                                                val snapshot = multiTrackProject
                                                exportScope.launch { if (!withContext(Dispatchers.IO) { multiTrackStore.write(snapshot) }) message = "The audio trim could not be saved." }
                                            },
                                            enabled = audioItem.sourceOutMs - audioItem.sourceInMs > 1L,
                                            valueRange = audioItem.sourceInMs.toFloat()..(audioItem.sourceOutMs - 1L).coerceAtLeast(audioItem.sourceInMs + 1L).toFloat()
                                        )
                                        Text("TRIM END · ${audioItem.sourceOutMs / 1_000L}s", color = Muted, fontSize = 9.sp)
                                        Slider(
                                            value = audioItem.sourceOutMs.toFloat(),
                                            onValueChange = { sourceOut ->
                                                val safeOut = sourceOut.toLong().coerceIn(audioItem.sourceInMs + 1L, audioItem.sourceOutMs)
                                                val updated = StudioMultiTrackEditor.trimItem(
                                                    multiTrackProject, track.id, audioItem.id, audioItem.sourceInMs, safeOut
                                                )
                                                if (updated != null) { multiTrackProject = updated; exported = null }
                                            },
                                            onValueChangeFinished = {
                                                val snapshot = multiTrackProject
                                                exportScope.launch { if (!withContext(Dispatchers.IO) { multiTrackStore.write(snapshot) }) message = "The audio trim could not be saved." }
                                            },
                                            enabled = audioItem.sourceOutMs - audioItem.sourceInMs > 1L,
                                            valueRange = (audioItem.sourceInMs + 1L).toFloat()..audioItem.sourceOutMs.toFloat()
                                        )
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    val midpoint = audioItem.sourceInMs + (audioItem.sourceOutMs - audioItem.sourceInMs) / 2L
                                                    val split = StudioMultiTrackEditor.splitItem(multiTrackProject, track.id, audioItem.id, midpoint)
                                                    if (split != null) {
                                                        multiTrackProject = split
                                                        exported = null
                                                        exportScope.launch { if (!withContext(Dispatchers.IO) { multiTrackStore.write(split) }) message = "The split audio clips could not be saved." }
                                                    }
                                                },
                                                enabled = audioItem.sourceOutMs - audioItem.sourceInMs > 1L,
                                                modifier = Modifier.weight(1f),
                                                colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)
                                            ) { Text("SPLIT CLIP", fontSize = 9.sp) }
                                            Button(
                                                onClick = {
                                                    val removed = StudioMultiTrackEditor.removeItem(multiTrackProject, track.id, audioItem.id)
                                                    if (removed != null) {
                                                        multiTrackProject = removed
                                                        exported = null
                                                        exportScope.launch { if (!withContext(Dispatchers.IO) { multiTrackStore.write(removed) }) message = "The audio clip removal could not be saved." }
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                                colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Muted)
                                            ) { Text("REMOVE CLIP", fontSize = 9.sp) }
                                        }
                                        Text("VOLUME · ${(audioItem.volume.coerceIn(0f, 1f) * 100).toInt()}%", color = Muted, fontSize = 9.sp)
                                        Slider(
                                            value = audioItem.volume.coerceIn(0f, 1f),
                                            onValueChange = { volume ->
                                                val updated = StudioMultiTrackEditor.setItemVolume(
                                                    multiTrackProject, track.id, audioItem.id, volume
                                                )
                                                if (updated != null) {
                                                    multiTrackProject = updated
                                                    exported = null
                                                }
                                            },
                                            onValueChangeFinished = {
                                                val snapshot = multiTrackProject
                                                exportScope.launch {
                                                    val saved = withContext(Dispatchers.IO) { multiTrackStore.write(snapshot) }
                                                    if (!saved) message = "The audio volume change could not be saved."
                                                }
                                            },
                                            valueRange = 0f..1f
                                        )
                                        val fadeLimitMs = audioItem.durationMs.coerceAtMost(5_000L).coerceAtLeast(1L)
                                        Text("FADE IN · ${audioItem.fadeInMs / 1_000f}s", color = Muted, fontSize = 9.sp)
                                        Slider(
                                            value = audioItem.fadeInMs.coerceIn(0L, fadeLimitMs).toFloat(),
                                            onValueChange = { value ->
                                                StudioMultiTrackEditor.setItemFades(
                                                    multiTrackProject, track.id, audioItem.id, value.toLong(), audioItem.fadeOutMs.coerceAtMost(audioItem.durationMs)
                                                )?.let { multiTrackProject = it; exported = null }
                                            },
                                            onValueChangeFinished = {
                                                val snapshot = multiTrackProject
                                                exportScope.launch { if (!withContext(Dispatchers.IO) { multiTrackStore.write(snapshot) }) message = "The audio fade-in could not be saved." }
                                            },
                                            valueRange = 0f..fadeLimitMs.toFloat()
                                        )
                                        Text("FADE OUT · ${audioItem.fadeOutMs / 1_000f}s", color = Muted, fontSize = 9.sp)
                                        Slider(
                                            value = audioItem.fadeOutMs.coerceIn(0L, fadeLimitMs).toFloat(),
                                            onValueChange = { value ->
                                                StudioMultiTrackEditor.setItemFades(
                                                    multiTrackProject, track.id, audioItem.id, audioItem.fadeInMs.coerceAtMost(audioItem.durationMs), value.toLong()
                                                )?.let { multiTrackProject = it; exported = null }
                                            },
                                            onValueChangeFinished = {
                                                val snapshot = multiTrackProject
                                                exportScope.launch { if (!withContext(Dispatchers.IO) { multiTrackStore.write(snapshot) }) message = "The audio fade-out could not be saved." }
                                            },
                                            valueRange = 0f..fadeLimitMs.toFloat()
                                        )
                                        Text(
                                            "STEREO PAN · " + when {
                                                audioItem.pan < -0.01f -> "L ${(-audioItem.pan * 100).toInt()}%"
                                                audioItem.pan > 0.01f -> "R ${(audioItem.pan * 100).toInt()}%"
                                                else -> "CENTRE"
                                            },
                                            color = Muted, fontSize = 9.sp
                                        )
                                        Slider(
                                            value = audioItem.pan,
                                            onValueChange = { value ->
                                                StudioMultiTrackEditor.setItemPan(multiTrackProject, track.id, audioItem.id, value)
                                                    ?.let { multiTrackProject = it; exported = null }
                                            },
                                            onValueChangeFinished = {
                                                val snapshot = multiTrackProject
                                                exportScope.launch { if (!withContext(Dispatchers.IO) { multiTrackStore.write(snapshot) }) message = "The audio pan setting could not be saved." }
                                            },
                                            valueRange = -1f..1f
                                        )
                                        Text("Stereo pan is applied to the exported movie mix; this preview remains centred.", color = Muted, fontSize = 8.sp)
                                    }
                                }
                            }
                            if (track.kind == StudioTrackKind.VIDEO) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    Text(if (videoTrackLocked) "UNLOCK VIDEO LANE" else "LOCK VIDEO LANE", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable { videoTrackLocked = !videoTrackLocked }.padding(5.dp))
                                }
                            }
                            if (track.items.isNotEmpty()) {
                                Text(track.items.joinToString("   ·   ") { "${formatStudioTimelineTime(it.timelineStartMs)}  +${formatStudioTimelineTime(it.durationMs)}" },
                                    color = Muted, fontSize = 9.sp)
                            } else {
                                Text("No items on this lane yet", color = Muted, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
        }
        }
        Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Background music", color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(backgroundName.ifBlank { "Optional · no music selected" }, color = if (backgroundAudio == null) Muted else Mint, fontSize = 11.sp)
                if (backgroundAudio != null) {
                    Text(
                        if (musicMuted) "MUSIC MUTED · TAP TO UNMUTE" else "MUTE BACKGROUND MUSIC",
                        color = Gold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { musicMuted = !musicMuted; exported = null }.padding(vertical = 4.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { audioPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)) { Text("ADD MUSIC") }
                    if (backgroundAudio != null) Button(onClick = { backgroundAudio = null; backgroundName = ""; exported = null },
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) { Text("REMOVE") }
                }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Improve your recorded sound", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Polish the original sound from your video clips. Background music stays unchanged. These ready-made effects work offline and use no AI.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                val voiceOptions = listOf<StudioVocalProfile?>(null) + StudioVocalProfile.values().toList()
                voiceOptions.chunked(3).forEach { optionRow ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        optionRow.forEach { profile ->
                            Button(
                                onClick = { movieVocalProfile = profile },
                                modifier = Modifier.weight(1f),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp, vertical = 7.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (movieVocalProfile == profile) Mint else Midnight,
                                    contentColor = if (movieVocalProfile == profile) Midnight else White
                                )
                            ) { Text(profile?.title ?: "NATURAL", fontSize = 8.sp, maxLines = 1) }
                        }
                        repeat(3 - optionRow.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text(if (movieVocalProfile == null) "NATURAL · original clip sound" else "ACTIVE · ${movieVocalProfile?.title}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        }
        if (selectedEditorSection == "Export") {
        Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Finished movie quality", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Original saves fastest when no edits are applied. Higher output sizes take longer and depend on your phone's encoder.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    StudioExportQuality.values().forEach { quality ->
                        Button(
                            onClick = { exportQuality = quality },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (exportQuality == quality) Mint else Midnight,
                                contentColor = if (exportQuality == quality) Midnight else White
                            )
                        ) { Text(quality.label, fontSize = 8.sp, maxLines = 1) }
                    }
                }
            }
        }
        Button(onClick = {
            var preflightCursor = 0L
            val preflightVideoItems = clips.mapIndexed { index, clip ->
                val item = StudioTimelineItem(
                    id = "preflight-video-$index",
                    sourceUri = clip.uri.toString(),
                    timelineStartMs = preflightCursor,
                    sourceInMs = clip.inMs,
                    sourceOutMs = clip.outMs,
                    playbackSpeed = clip.playbackSpeed
                )
                preflightCursor += clip.timelineDurationMs
                item
            }
            val preflightTracks = mutableListOf(
                StudioTimelineTrack("video-main", "Main video", StudioTrackKind.VIDEO, items = preflightVideoItems)
            )
            if (backgroundAudio != null) {
                preflightTracks += StudioTimelineTrack(
                    "audio-music", "Background music", StudioTrackKind.AUDIO, muted = musicMuted,
                    items = listOf(StudioTimelineItem("music-bed", backgroundAudio.toString(), 0L, 0L, preflightCursor.coerceAtLeast(1L)))
                )
            }
            val preflight = StudioRenderPlanBuilder.build(StudioMultiTrackProject(preflightTracks, preflightCursor))
            val trackCoverageErrors = StudioMovieExportCoverageGuard.validate(multiTrackProject)
            val capabilityAssessment = if (clips.isNotEmpty()) {
                StudioExportCapabilityPlanner.assess(
                    requested = exportQuality,
                    durationMs = preflightCursor,
                    device = StudioExportDeviceCapabilityProbe.inspect(context),
                    requiresVideoEncoding = clips.singleOrNull()?.let { clip ->
                        !StudioFastExportPlanner.canCopyOriginal(
                            StudioFastExportConditions(
                                clipCount = clips.size,
                                isFullLength = clip.inMs == 0L && clip.outMs == clip.durationMs,
                                sourceMimeType = context.contentResolver.getType(clip.uri),
                                hasVisualEdits = brightness != 0f || contrast != 0f || saturation != 0f ||
                                    chromaKeyEnabled || manualMaskEnabled || meshWarpEnabled || clip.playbackSpeed != 1f ||
                                    textOverlay.text.isNotBlank() || exportQuality != StudioExportQuality.ORIGINAL,
                                hasCaptions = captionLayers.isNotEmpty(),
                                hasParticleEffects = selectedParticlePreset != null,
                                hasMusic = backgroundAudio != null && !musicMuted,
                                hasReplacementBackground = replacementBackground != null,
                                hasTransition = transitionStyle != StudioVideoTransitionStyle.CUT,
                                hasAdditionalAudio = multiTrackProject.tracks.any { track ->
                                    track.kind == StudioTrackKind.AUDIO && track.id != "audio-music" &&
                                        !track.muted && track.items.isNotEmpty()
                                },
                                hasClipAudioProcessing = movieVocalProfile != null,
                                has3DScene = remembered3DModelUri != null
                            )
                        )
                    } ?: true
                )
            } else null
            if (clips.isEmpty()) {
                message = "Add at least one video clip before exporting."
            } else if ((chromaKeyEnabled || manualMaskEnabled) && replacementBackground == null) {
                message = "Choose a replacement image or video before exporting the chroma-keyed film."
            } else if (trackCoverageErrors.isNotEmpty()) {
                message = "Your saved edits are safe, but this movie arrangement cannot be exported yet: " + trackCoverageErrors.joinToString(" ")
            } else if (!preflight.isValid) {
                message = "Export preflight stopped: " + preflight.errors.joinToString(" ")
            } else if (capabilityAssessment != null && !capabilityAssessment.canStart) {
                message = capabilityAssessment.recommendedQuality?.let {
                    "This phone does not report support for ${exportQuality.label}. Select ${it.label} and try again; NeaRer will not silently reduce your chosen quality."
                } ?: capabilityAssessment.errors.joinToString(" ")
            } else {
                exporting = true
                exported = null
                exportProgress = 0
                exportCancellationRequested = false
                val editsPreventTransmux = brightness != 0f || contrast != 0f || saturation != 0f ||
                    chromaKeyEnabled || manualMaskEnabled || meshWarpEnabled || textOverlay.text.isNotBlank() ||
                    captionLayers.isNotEmpty() || selectedParticlePreset != null ||
                    transitionStyle != StudioVideoTransitionStyle.CUT ||
                    replacementBackground != null || exportQuality != StudioExportQuality.ORIGINAL ||
                    clips.any { it.isImage || it.inMs != 0L || it.outMs != it.durationMs || it.playbackSpeed != 1f ||
                        context.contentResolver.getType(it.uri)?.equals("video/mp4", ignoreCase = true) != true }
                val videoSignatures = if (!editsPreventTransmux && clips.size > 1) {
                    clips.map { clip -> StudioVideoTransmuxProbe.inspect(context, clip.uri) }
                } else emptyList()
                val allowVideoTransmux = StudioVideoTransmuxPlanner.canTransmux(
                    signatures = videoSignatures,
                    clipsAreFullLength = !editsPreventTransmux,
                    effectsAreAbsent = !editsPreventTransmux,
                    speedIsNormal = clips.all { it.playbackSpeed == 1f },
                    originalQualitySelected = exportQuality == StudioExportQuality.ORIGINAL
                )
                val allowTrimOptimization = clips.singleOrNull()?.let { clip ->
                    !clip.isImage && (clip.inMs > 0L || clip.outMs < clip.durationMs) &&
                        clip.playbackSpeed == 1f &&
                        context.contentResolver.getType(clip.uri)?.equals("video/mp4", ignoreCase = true) == true &&
                        brightness == 0f && contrast == 0f && saturation == 0f &&
                        !chromaKeyEnabled && !manualMaskEnabled && !meshWarpEnabled && replacementBackground == null &&
                        textOverlay.text.isBlank() && captionLayers.isEmpty() && selectedParticlePreset == null &&
                        transitionStyle == StudioVideoTransitionStyle.CUT &&
                        exportQuality == StudioExportQuality.ORIGINAL
                } == true
                message = if (allowVideoTransmux) "Preparing a no-reencode MP4 join…" else if (allowTrimOptimization) "Preparing an optimized MP4 trim…" else "Preparing the complete movie export…"
                val videoItems = clips.mapIndexed { clipIndex, clip ->
                    val item = mediaItemForClip(clip)
                    // Audio is rendered separately through the offline PCM/AAC pipeline so clip
                    // sound and music are mixed once, not duplicated by Transformer.
                    val editedBuilder = EditedMediaItem.Builder(item).setRemoveAudio(true)
                    if (clip.isImage) editedBuilder.setFrameRate(30)
                    else if (clip.playbackSpeed != 1f) {
                        editedBuilder.setSpeed(speedProviderForClip(clip.playbackSpeed))
                        editedBuilder.setFrameRate(60)
                    }
                    editedBuilder.setEffects(Effects(emptyList(), videoEffects(clipIndex))).build()
                }
                val crossfadeComposition = if (transitionStyle == StudioVideoTransitionStyle.CROSSFADE) {
                    StudioCrossfadeMedia3SequenceBuilder.build(
                        items = videoItems,
                        clipDurationsMs = clips.map { it.timelineDurationMs },
                        transitionDurationMs = transitionDurationMs,
                        replacementBackgroundLayout = replacementBackground
                            ?.takeIf { chromaKeyEnabled || manualMaskEnabled }
                            ?.let { backgroundLayout }
                    )
                } else null
                val exportTimelinePlan = crossfadeComposition?.plan
                    ?: StudioCrossfadeCompositionPlanner.plan(
                        clips.map { it.timelineDurationMs }, 0, enabled = false
                    )
                val exportDurationMs = (exportTimelinePlan.durationUs / 1_000L).coerceAtLeast(1L)
                val sequences = mutableListOf<EditedMediaItemSequence>()
                if (crossfadeComposition != null) sequences.addAll(crossfadeComposition.videoSequences)
                else sequences.add(EditedMediaItemSequence.Builder(videoItems).build())
                if ((chromaKeyEnabled || manualMaskEnabled) && replacementBackground != null) {
                    val backgroundUri = replacementBackground!!
                    val backgroundMime = context.contentResolver.getType(backgroundUri).orEmpty()
                    val backgroundMedia = if (backgroundMime.startsWith("image/")) {
                        MediaItem.Builder().setUri(backgroundUri).setImageDurationMs(exportDurationMs).build()
                    } else {
                        MediaItem.fromUri(backgroundUri)
                    }
                    val backgroundItem = EditedMediaItem.Builder(backgroundMedia).setRemoveAudio(true).build()
                    sequences.add(EditedMediaItemSequence.Builder(listOf(backgroundItem))
                        .setIsLooping(!backgroundMime.startsWith("image/")).build())
                }
                val exportHasReplacementBackground = (chromaKeyEnabled || manualMaskEnabled) && replacementBackground != null
                val exportHasExtraVideoRows = multiTrackProject.tracks.any {
                    it.kind == StudioTrackKind.VIDEO && it.id != "video-main" && it.items.isNotEmpty()
                }
                val exportOverlayAssembly = if (exportHasExtraVideoRows) {
                    val backgroundLayouts = if (exportHasReplacementBackground) {
                        StudioReplacementBackgroundLayoutPlanner.layouts(backgroundLayout)
                    } else emptyList()
                    val baseInputCount = (crossfadeComposition?.videoSequences?.size ?: 1) +
                        if (exportHasReplacementBackground) 1 else 0
                    val baseLayouts = if (crossfadeComposition != null) {
                        val foregroundTemplate = backgroundLayouts.firstOrNull()
                            ?: StudioCompositorLayerLayout(0, -1f, -1f, 1f, 1f, zIndex = 1)
                        crossfadeComposition.plan.clips.map { window ->
                            foregroundTemplate.copy(inputId = window.inputId, zIndex = clips.size - window.inputId)
                        } + if (exportHasReplacementBackground) {
                            listOf(backgroundLayouts.last().copy(inputId = clips.size, zIndex = 0))
                        } else emptyList()
                    } else if (exportHasReplacementBackground) {
                        backgroundLayouts
                    } else {
                        listOf(StudioCompositorLayerLayout(0, -1f, -1f, 1f, 1f, zIndex = 0))
                    }
                    StudioMultiTrackVideoSequenceAssembler.build(
                        project = multiTrackProject,
                        baseInputCount = baseInputCount,
                        baseLayouts = baseLayouts,
                        crossfadeTransitions = crossfadeComposition?.plan?.transitions ?: emptyList(),
                        speedProviderForSpeed = { speed -> speedProviderForClip(speed) }
                    ).also { assembly ->
                        require(assembly.isValid) {
                            "Extra video rows cannot be exported: ${assembly.errors.joinToString(" ")}"
                        }
                    }
                } else null
                exportOverlayAssembly?.let { sequences.addAll(it.sequences) }
                val compositionBuilder = Composition.Builder(sequences)
                var exportScene: StudioFilamentMovieScene? = null
                when {
                    exportOverlayAssembly != null -> compositionBuilder
                        .setVideoCompositorSettings(exportOverlayAssembly.compositorSettings)
                    crossfadeComposition != null -> compositionBuilder
                        .setVideoCompositorSettings(crossfadeComposition.compositorSettings)
                    (chromaKeyEnabled || manualMaskEnabled) && replacementBackground != null -> compositionBuilder
                        .setVideoCompositorSettings(StudioMedia3VideoCompositorSettings(StudioReplacementBackgroundLayoutPlanner.layouts(backgroundLayout)))
                }
                val composition = compositionBuilder.build()
                val outputDirectory = File(context.filesDir, "studio-exports")
                val exportId = UUID.randomUUID().toString()
                val pending = StudioExportFiles.pendingFile(outputDirectory, exportId)
                val finalOutput = StudioExportFiles.finalFile(outputDirectory, exportId)
                exportPendingFile = pending

                runCatching {
                    if (!outputDirectory.exists() && !outputDirectory.mkdirs()) {
                        error("Could not create the export folder. Check available storage.")
                    }
                    val timelineCursor = exportDurationMs
                    val audioClips = clips.mapIndexed { index, clip ->
                        val window = exportTimelinePlan.clips[index]
                        val fadeInMs = exportTimelinePlan.transitions
                            .firstOrNull { it.incomingInputId == index }?.durationUs?.div(1_000L) ?: 0L
                        val fadeOutMs = exportTimelinePlan.transitions
                            .firstOrNull { it.outgoingInputId == index }?.durationUs?.div(1_000L) ?: 0L
                        StudioMovieExportClip(
                            id = "clip-$index-${clip.uri.toString().hashCode()}",
                            sourceUri = clip.uri.toString(),
                            sourceDurationMs = clip.durationMs,
                            timelineStartMs = window.startUs / 1_000L,
                            sourceInMs = clip.inMs,
                            sourceOutMs = clip.outMs,
                            isImage = clip.isImage,
                            playbackSpeed = clip.playbackSpeed,
                            vocalProfile = movieVocalProfile,
                            fadeInMs = fadeInMs,
                            fadeOutMs = fadeOutMs
                        )
                    }
                    exportJob = exportScope.launch {
                        try {
                            exportScene = if (remembered3DModelUri != null) {
                                withContext(Dispatchers.IO) {
                                    StudioFilamentMovieSceneLoader.loadRemembered(
                                        context = context,
                                        durationMs = exportDurationMs,
                                        frameRate = StudioMovieFrameRateResolver.resolve(
                                            context,
                                            clips.firstOrNull { !it.isImage }?.uri,
                                            hasSpeedAdjustedVideo = clips.any { !it.isImage && it.playbackSpeed != 1f }
                                        ),
                                        projectId = projectId
                                    )
                                }
                            } else null
                            exportScene?.let { scene ->
                                val parityErrors = StudioMovieSceneParityPolicy.validate(
                                    previewSceneFingerprint.takeIf { useCompositionPreview }, scene
                                )
                                check(parityErrors.isEmpty()) { parityErrors.joinToString(" ") }
                            }
                            val result = StudioOfflineMovieExportCoordinator.export(
                                context = context,
                                request = StudioOfflineMovieExportRequest(
                                    composition = composition,
                                    clips = audioClips,
                                    musicUri = backgroundAudio?.toString(),
                                    musicMuted = musicMuted,
                                    audioTracks = multiTrackProject.tracks,
                                    outputFile = pending,
                                    workingDirectory = outputDirectory,
                                    minimumDurationMs = timelineCursor,
                                    fastCopySourceUri = clips.singleOrNull()?.takeIf { clip ->
                                        movieVocalProfile == null && StudioFastExportPlanner.canCopyOriginal(
                                            StudioFastExportConditions(
                                                clipCount = clips.size,
                                                isFullLength = clip.inMs == 0L && clip.outMs == clip.durationMs,
                                                sourceMimeType = context.contentResolver.getType(clip.uri),
                                                hasVisualEdits = brightness != 0f || contrast != 0f || saturation != 0f || chromaKeyEnabled || manualMaskEnabled || meshWarpEnabled || clip.playbackSpeed != 1f || textOverlay.text.isNotBlank() || exportQuality != StudioExportQuality.ORIGINAL,
                                                hasCaptions = captionLayers.isNotEmpty(),
                                                hasParticleEffects = selectedParticlePreset != null,
                                                hasMusic = (backgroundAudio != null && !musicMuted) ||
                                                    multiTrackProject.tracks.any { track ->
                                                        track.kind == StudioTrackKind.AUDIO && track.id != "audio-music" &&
                                                            !track.muted && track.items.isNotEmpty()
                                                    },
                                                hasReplacementBackground = replacementBackground != null,
                                                hasTransition = transitionStyle != StudioVideoTransitionStyle.CUT
                                            )
                                        )
                                    }?.uri?.toString(),
                                    videoBitrate = exportQuality.targetBitrate,
                                    transmuxVideo = allowVideoTransmux,
                                    allowTrimOptimization = allowTrimOptimization,
                                    expectedVideoHeight = exportQuality.targetHeight,
                                    filamentScene = exportScene
                                ),
                                onProgress = { stage, percent ->
                                    val warnings = capabilityAssessment?.warnings.orEmpty()
                                    message = if (warnings.isEmpty()) stage else stage + " · " + warnings.joinToString(" ")
                                    exportProgress = percent
                                }
                            )
                            if (exportCancellationRequested) {
                                StudioExportFiles.discard(pending)
                                exported = null
                                message = "Export cancelled. Temporary media was removed; your project and original clips are safe."
                            } else if (StudioExportFiles.publish(pending, finalOutput)) {
                                exported = finalOutput
                                exportProgress = 100
                                message = "Film export complete · ${result.bytes / (1024L * 1024L)} MB · ${(result.elapsedMs / 1_000L)}s. Original clips remain unchanged."
                                val exportWarnings = result.warnings + capabilityAssessment?.warnings.orEmpty()
                                if (exportWarnings.isNotEmpty()) message += " " + exportWarnings.joinToString(" ")
                            } else {
                                StudioExportFiles.discard(pending)
                                exported = null
                                message = "The assembled movie did not pass the final file safety check. Your project is still saved."
                            }
                        } catch (cancelled: CancellationException) {
                            StudioExportFiles.discard(pending)
                            exported = null
                            message = "Export cancelled. Temporary media was removed; your project and original clips are safe."
                        } catch (failure: Throwable) {
                            StudioExportFiles.discard(pending)
                            exported = null
                            exportProgress = null
                            message = if (exportCancellationRequested) {
                                "Export cancelled. Temporary media was removed; your project and original clips are safe."
                            } else {
                                "Film export failed: ${failure.message ?: "unsupported source combination or device encoder error"}. Your project is still saved."
                            }
                        } finally {
                            exporting = false
                            exportJob = null
                            exportPendingFile = null
                        }
                    }
                }.onFailure { failure ->
                    StudioExportFiles.discard(pending)
                    exporting = false
                    exportJob = null
                    exportPendingFile = null
                    exportProgress = null
                    message = "Could not start film export: ${failure.message ?: "unknown error"}. Your project is still saved."
                }
            }
        }, enabled = !exporting && freezingClipIndex == null && clips.isNotEmpty(), modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight), shape = RoundedCornerShape(14.dp)) {
            Text(if (exporting) "Making your movie…" else "Save finished movie", fontWeight = FontWeight.Bold)
        }
        if (exporting) {
            Text(
                exportProgress?.let { "EXPORT PROGRESS · $it%" } ?: "EXPORT PROGRESS · Preparing encoder…",
                color = Mint,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            if (exportProgress == null) {
                androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = exportProgress!!.coerceIn(0, 100) / 100f,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Button(
                onClick = {
                    if (exportJob != null) {
                        exportCancellationRequested = true
                        message = "Cancelling export safely…"
                        exportJob?.cancel()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)
            ) { Text("CANCEL EXPORT") }
        }
        Text(message, color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
        exported?.let { file ->
            Button(onClick = {
                runCatching {
                    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("video/mp4")
                        .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share NeaRer film"))
                }.onFailure { message = "Could not share video: ${it.message}" }
            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)) {
                Text("SHARE EXPORTED VIDEO")
            }
        }
        Text("The timeline, trims, colour grade, title and timed caption layers are saved locally. Crossfades use separate overlapping video sequences with timed alpha and audio envelopes; the multi-input Media3 preview/export path still needs physical-device playback verification.", color = Muted, fontSize = 10.sp, lineHeight = 16.sp)
        }
        }
    }
}


private fun formatStudioTimelineTime(milliseconds: Long): String {
    val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return String.format("%d:%02d", seconds / 60L, seconds % 60L)
}
