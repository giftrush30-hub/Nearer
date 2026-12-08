package com.nearer.app

import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.audio.ToInt16PcmAudioProcessor
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

private data class StudioMixTrack(
    val uri: Uri,
    val name: String,
    val durationMs: Long,
    val muted: Boolean = false,
    val gain: Float = 1f,
    val pan: Float = 0f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val lowGainDb: Float = 0f,
    val midGainDb: Float = 0f,
    val highGainDb: Float = 0f,
    val reverbMix: Float = 0f,
    val clipStartMs: Long = 0L,
    val clipEndMs: Long = durationMs,
    val startOffsetMs: Long = 0L,
    val tempoPoints: List<StudioTempoPoint> = emptyList()
) {
    fun toProjectState() = StudioAudioProjectTrackState(
        uri = uri.toString(), name = name, durationMs = durationMs, muted = muted,
        gain = gain, pan = pan, fadeInMs = fadeInMs, fadeOutMs = fadeOutMs,
        lowGainDb = lowGainDb, midGainDb = midGainDb, highGainDb = highGainDb, reverbMix = reverbMix,
        clipStartMs = clipStartMs, clipEndMs = clipEndMs, startOffsetMs = startOffsetMs,
        tempoPoints = tempoPoints
    )
}

@OptIn(androidx.media3.common.util.UnstableApi::class, ExperimentalApi::class)
@Composable
internal fun StudioAudioMixerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val exportValidationScope = rememberCoroutineScope()
    val projectPreferences = remember(context) { context.getSharedPreferences("nearer_studio_audio_project", android.content.Context.MODE_PRIVATE) }
    val projects = remember(context) {
        mutableStateListOf<StudioAudioProjectLibraryEntry>().apply {
            addAll(StudioAudioProjectLibraryCodec.decode(projectPreferences.getString("projects_v1", null)))
            if (isEmpty()) add(StudioAudioProjectLibraryEntry(
                id = "studio-default", name = "My First Mix", updatedAtMs = System.currentTimeMillis(),
                tracks = StudioAudioProjectCodec.decode(projectPreferences.getString("tracks_v1", null))
            ))
        }
    }
    var currentProjectId by remember(context) { mutableStateOf(projects.first().id) }
    val currentProject = projects.firstOrNull { it.id == currentProjectId } ?: projects.first()
    var timelineZoom by remember(currentProjectId) { mutableStateOf(1) }
    val timelineScrollState = rememberScrollState()
    LaunchedEffect(currentProjectId, timelineZoom) { timelineScrollState.scrollTo(0) }
    val tracks = remember(context) {
        mutableStateListOf<StudioMixTrack>().apply {
            addAll(projects.first().tracks.map { saved -> StudioMixTrack(
                Uri.parse(saved.uri), saved.name, saved.durationMs, saved.muted, saved.gain, saved.pan,
                saved.fadeInMs, saved.fadeOutMs, saved.lowGainDb, saved.midGainDb, saved.highGainDb, saved.reverbMix,
                saved.clipStartMs, saved.clipEndMs, saved.startOffsetMs, saved.tempoPoints
            ) })
        }
    }
    LaunchedEffect(currentProjectId, tracks.map { it.toProjectState() }, currentProject.bpm, currentProject.beatDivision, currentProject.snapEnabled) {
        val index = projects.indexOfFirst { it.id == currentProjectId }
        if (index >= 0) {
            projects[index] = projects[index].copy(tracks = tracks.map { it.toProjectState() }, updatedAtMs = System.currentTimeMillis())
            projectPreferences.edit().putString("projects_v1", StudioAudioProjectLibraryCodec.encode(projects.toList())).remove("tracks_v1").apply()
        }
    }
    var showProjectPicker by remember { mutableStateOf(false) }
    var showProjectNameDialog by remember { mutableStateOf(false) }
    var showDeleteProjectDialog by remember { mutableStateOf(false) }
    var projectNameDraft by remember { mutableStateOf("") }
    var creatingProject by remember { mutableStateOf(true) }
    var exported by remember { mutableStateOf<File?>(null) }
    fun switchProject(project: StudioAudioProjectLibraryEntry) {
        val oldIndex = projects.indexOfFirst { it.id == currentProjectId }
        if (oldIndex >= 0) projects[oldIndex] = projects[oldIndex].copy(tracks = tracks.map { it.toProjectState() }, updatedAtMs = System.currentTimeMillis())
        tracks.clear()
        tracks.addAll(project.tracks.map { saved -> StudioMixTrack(
            Uri.parse(saved.uri), saved.name, saved.durationMs, saved.muted, saved.gain, saved.pan,
            saved.fadeInMs, saved.fadeOutMs, saved.lowGainDb, saved.midGainDb, saved.highGainDb, saved.reverbMix,
            saved.clipStartMs, saved.clipEndMs, saved.startOffsetMs, saved.tempoPoints
        ) })
        currentProjectId = project.id
        exported = null
    }
    var exporting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Build a layered mix from voice, music and sound effects stored on your phone.") }
    var previewUri by remember { mutableStateOf<Uri?>(null) }
    var finalMixSelected by remember { mutableStateOf(false) }
    var finalMixPlaying by remember { mutableStateOf(false) }
    var expandedTrackEffects by remember { mutableStateOf(setOf<String>()) }
    val waveformByUri = remember { mutableStateMapOf<String, List<Float>>() }
    var waveformRequestUri by remember { mutableStateOf<String?>(null) }
    var waveformLoadingUri by remember { mutableStateOf<String?>(null) }
    val previewPanProcessor = remember(context) { StudioPreviewPanAudioProcessor() }
    val previewPlayer = remember(context, previewPanProcessor) {
        ExoPlayer.Builder(context, StudioPreviewAudioRenderersFactory(context, previewPanProcessor)).build()
    }

    // Audition the same bounded 20 ms tempo curve used by export. ExoPlayer reports the
    // source-media playhead, so speedAt() consumes the saved source-time keyframes directly.
    // Stop polling when no clip preview is selected, and back off while playback is paused.
    LaunchedEffect(previewPlayer, previewUri, finalMixSelected) {
        if (previewUri == null || finalMixSelected) {
            previewPlayer.setPlaybackParameters(PlaybackParameters(1f, 1f))
            return@LaunchedEffect
        }
        var appliedSpeed = 1f
        while (true) {
            val activeTrack = tracks.firstOrNull { it.uri == previewUri }
            if (activeTrack != null && previewPlayer.isPlaying) {
                val sourcePositionMs = previewPlayer.currentPosition.coerceAtLeast(0L)
                val nextSpeed = StudioTempoAutomationPolicy.speedAt(
                    activeTrack.tempoPoints,
                    sourcePositionMs
                )
                if (kotlin.math.abs(nextSpeed - appliedSpeed) >= 0.005f) {
                    previewPlayer.setPlaybackParameters(PlaybackParameters(nextSpeed, 1f))
                    appliedSpeed = nextSpeed
                }
            } else if (appliedSpeed != 1f) {
                previewPlayer.setPlaybackParameters(PlaybackParameters(1f, 1f))
                appliedSpeed = 1f
            }
            delay(if (previewPlayer.isPlaying) StudioTempoAutomationPolicy.STEP_MS else 100L)
        }
    }

    LaunchedEffect(currentProjectId, tracks.map { it.uri.toString() }, waveformRequestUri) {
        val key = waveformRequestUri ?: return@LaunchedEffect
        val target = tracks.firstOrNull { it.uri.toString() == key }
        if (target != null && waveformByUri[key] == null) {
            waveformLoadingUri = key
            try {
                val waveform = StudioAudioWaveformExtractor.extract(context, target.uri, target.durationMs)
                waveformByUri[key] = waveform.peaks
                message = "Real audio waveform generated · ${waveform.peaks.size} amplitude windows."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                message = "Waveform unavailable: ${error.message ?: "this audio format could not be decoded"}"
            } finally {
                if (waveformLoadingUri == key) waveformLoadingUri = null
                if (waveformRequestUri == key) waveformRequestUri = null
            }
        }
    }

    DisposableEffect(previewPlayer) {
        val playbackListener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                finalMixPlaying = isPlaying
            }
        }
        previewPlayer.addListener(playbackListener)
        onDispose {
            previewPlayer.removeListener(playbackListener)
            previewPlayer.release()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { selected ->
        selected.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (tracks.none { it.uri == uri } && tracks.size < 8) {
                    val name = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Audio track"
                    val duration = readStudioAudioDuration(context, uri)
                    tracks.add(StudioMixTrack(uri, name, duration))
                }
            }.onFailure { message = "Could not add one of the selected files: ${it.message ?: "access unavailable"}" }
        }
        if (tracks.size >= 8) message = "Eight tracks added. Each track now has its own mix controls."
        exported = null
    }

    if (showProjectPicker) AlertDialog(
        onDismissRequest = { showProjectPicker = false },
        title = { Text("Your Studio projects") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            projects.sortedByDescending { it.updatedAtMs }.forEach { project ->
                Button(onClick = { switchProject(project); showProjectPicker = false },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (project.id == currentProjectId) Mint else Panel,
                        contentColor = if (project.id == currentProjectId) Midnight else White
                    )) { Text("${if (project.id == currentProjectId) "✓  " else ""}${project.name} · ${project.tracks.size} tracks") }
            }
        } },
        confirmButton = { Button(onClick = { showProjectPicker = false }) { Text("Close") } }
    )
    if (showProjectNameDialog) AlertDialog(
        onDismissRequest = { showProjectNameDialog = false },
        title = { Text(if (creatingProject) "Create a project" else "Rename project") },
        text = { OutlinedTextField(value = projectNameDraft, onValueChange = { projectNameDraft = it.take(48) },
            label = { Text("Project name") }, singleLine = true) },
        confirmButton = { Button(onClick = {
            val safeName = StudioAudioProjectLibraryCodec.normalizeName(projectNameDraft)
            if (creatingProject) {
                val previousIndex = projects.indexOfFirst { it.id == currentProjectId }
                if (previousIndex >= 0) projects[previousIndex] = projects[previousIndex].copy(
                    tracks = tracks.map { it.toProjectState() },
                    updatedAtMs = System.currentTimeMillis()
                )
                val created = StudioAudioProjectLibraryEntry(java.util.UUID.randomUUID().toString(), safeName, System.currentTimeMillis(), emptyList())
                projects.add(created)
                tracks.clear()
                currentProjectId = created.id
                exported = null
            } else {
                val renamed = StudioAudioProjectLibraryCodec.rename(
                    projects = projects.toList(),
                    projectId = currentProjectId,
                    rawName = safeName,
                    activeTracks = tracks.map { it.toProjectState() },
                    updatedAtMs = System.currentTimeMillis()
                )
                projects.clear()
                projects.addAll(renamed)
                projectPreferences.edit()
                    .putString("projects_v1", StudioAudioProjectLibraryCodec.encode(renamed))
                    .apply()
            }
            showProjectNameDialog = false
        }) { Text(if (creatingProject) "CREATE" else "SAVE") } },
        dismissButton = { Button(onClick = { showProjectNameDialog = false }) { Text("Cancel") } }
    )
    if (showDeleteProjectDialog) AlertDialog(
        onDismissRequest = { showDeleteProjectDialog = false },
        title = { Text("Delete this project?") },
        text = { Text("Only the saved arrangement is removed. Your original audio files are never deleted.") },
        confirmButton = { Button(onClick = {
            val remainingProjects = StudioAudioProjectLibraryCodec.delete(
                projects = projects.toList(),
                projectId = currentProjectId,
                replacementId = java.util.UUID.randomUUID().toString(),
                updatedAtMs = System.currentTimeMillis()
            )
            projects.clear()
            projects.addAll(remainingProjects)
            val replacement = projects.first()
            tracks.clear()
            tracks.addAll(replacement.tracks.map { saved -> StudioMixTrack(
                Uri.parse(saved.uri), saved.name, saved.durationMs, saved.muted, saved.gain, saved.pan,
                saved.fadeInMs, saved.fadeOutMs, saved.lowGainDb, saved.midGainDb, saved.highGainDb, saved.reverbMix,
                saved.clipStartMs, saved.clipEndMs, saved.startOffsetMs, saved.tempoPoints
            ) })
            currentProjectId = replacement.id
            exported = null
            showDeleteProjectDialog = false
        }) { Text("Delete") } },
        dismissButton = { Button(onClick = { showDeleteProjectDialog = false }) { Text("Cancel") } }
    )
    Column(
        Modifier.fillMaxSize().background(Midnight).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("‹  Studio", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
            Text("Audio Studio", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(currentProject.name, color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text("${tracks.size} TRACKS", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Your audio projects  ·  ${projects.size}/20", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text("Manage projects saved on this phone", color = Muted, fontSize = 10.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Button(onClick = { showProjectPicker = true }, modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)) { Text("Open", fontSize = 10.sp) }
                    Button(onClick = { creatingProject = true; projectNameDraft = ""; showProjectNameDialog = true },
                        enabled = projects.size < 20, modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)) { Text("＋ New", fontSize = 10.sp) }
                    Button(onClick = { creatingProject = false; projectNameDraft = currentProject.name; showProjectNameDialog = true },
                        modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) { Text("Rename", fontSize = 10.sp) }
                    Button(onClick = { showDeleteProjectDialog = true }, enabled = projects.size > 1,
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Muted)) { Text("×") }
                }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Beat and timing guide", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("${currentProject.bpm} BPM  ·  ${when (currentProject.beatDivision) { 1 -> "QUARTER NOTES"; 2 -> "EIGHTH NOTES"; else -> "SIXTEENTH NOTES" }}",
                    color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Slider(
                    value = currentProject.bpm.toFloat(),
                    onValueChange = { value ->
                        val projectIndex = projects.indexOfFirst { it.id == currentProjectId }
                        if (projectIndex >= 0) projects[projectIndex] = projects[projectIndex].copy(
                            bpm = StudioAudioBeatGridPolicy.normalizeBpm(value.toInt())
                        )
                    },
                    valueRange = StudioAudioBeatGridPolicy.MIN_BPM.toFloat()..StudioAudioBeatGridPolicy.MAX_BPM.toFloat(),
                    steps = StudioAudioBeatGridPolicy.MAX_BPM - StudioAudioBeatGridPolicy.MIN_BPM - 1
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 4).forEach { division ->
                        val label = when (division) { 1 -> "¼ NOTE"; 2 -> "⅛ NOTE"; else -> "1/16 NOTE" }
                        Button(
                            onClick = {
                                val projectIndex = projects.indexOfFirst { it.id == currentProjectId }
                                if (projectIndex >= 0) projects[projectIndex] = projects[projectIndex].copy(beatDivision = division)
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (currentProject.beatDivision == division) Mint else Midnight,
                                contentColor = if (currentProject.beatDivision == division) Midnight else White
                            )
                        ) { Text(label, fontSize = 8.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Line up sound clips with the beat", color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(if (currentProject.snapEnabled) "Track positions lock to the nearest grid line" else "Free positioning · no beat snapping",
                            color = Muted, fontSize = 9.sp)
                    }
                    Switch(
                        checked = currentProject.snapEnabled,
                        onCheckedChange = { enabled ->
                            val projectIndex = projects.indexOfFirst { it.id == currentProjectId }
                            if (projectIndex >= 0) projects[projectIndex] = projects[projectIndex].copy(snapEnabled = enabled)
                        }
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Arrange your audio", color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        StudioAudioTimelineViewportPolicy.ZOOM_LEVELS.forEach { zoom ->
                            Button(
                                onClick = { timelineZoom = zoom },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (timelineZoom == zoom) Mint else Midnight,
                                    contentColor = if (timelineZoom == zoom) Midnight else White
                                )
                            ) { Text("${zoom}×", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                Text(
                    "Showing ${StudioAudioTimelineViewportPolicy.visibleDurationMs(timelineZoom) / 1_000}s at once · swipe sideways to move along the mix",
                    color = Muted, fontSize = 8.sp
                )
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val viewportWidth = maxWidth
                    val contentWidth = viewportWidth * timelineZoom.toFloat()
                    Row(Modifier.fillMaxWidth().horizontalScroll(timelineScrollState)) {
                        Column(Modifier.width(contentWidth)) {
                            Canvas(Modifier.fillMaxWidth().height(76.dp)) {
                                val windowMs = StudioAudioTimelineViewportPolicy.DURATION_MS
                                val interval = StudioAudioBeatGridPolicy.gridIntervalMs(currentProject.bpm, currentProject.beatDivision)
                                val tickCount = (windowMs / interval).toInt()
                                val showSubdivisions = interval.toFloat() / windowMs.toFloat() * size.width >= 4.dp.toPx()
                                for (tick in 0..tickCount) {
                                    val isBar = tick % (currentProject.beatDivision * 4) == 0
                                    val isBeat = tick % currentProject.beatDivision == 0
                                    if (isBar || isBeat || showSubdivisions) {
                                        val x = tick.toFloat() * interval.toFloat() / windowMs.toFloat() * size.width
                                        val tickHeight = when { isBar -> 7.dp.toPx(); isBeat -> 5.dp.toPx(); else -> 3.dp.toPx() }
                                        val color = when { isBar -> Gold; isBeat -> Mint; else -> Color(0xFF52636D) }
                                        drawLine(color, Offset(x, 0f), Offset(x, tickHeight), if (isBar) 2.dp.toPx() else 1.dp.toPx())
                                    }
                                }
                                val laneHeight = 6.dp.toPx()
                                val laneGap = 2.dp.toPx()
                                tracks.forEachIndexed { index, track ->
                                    val startMs = track.startOffsetMs.coerceIn(0L, windowMs)
                                    val remainingMs = (windowMs - startMs).coerceAtLeast(1L)
                                    val clipMs = (track.durationMs.takeIf { it > 0L } ?: 1_500L).coerceAtMost(remainingMs)
                                    val left = startMs.toFloat() / windowMs * size.width
                                    val barWidth = (clipMs.toFloat() / windowMs * size.width).coerceAtLeast(3.dp.toPx())
                                    val top = 12.dp.toPx() + index * (laneHeight + laneGap)
                                    drawRect(Color(0xFF26364E), Offset(0f, top), Size(size.width, laneHeight))
                                    drawRect(
                                        color = if (track.muted) Color(0xFF667085) else if (index % 2 == 0) Gold else Mint,
                                        topLeft = Offset(left, top),
                                        size = Size(barWidth.coerceAtMost((size.width - left).coerceAtLeast(0f)), laneHeight)
                                    )
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("0:00", color = Muted, fontSize = 8.sp)
                                Text("0:10", color = Muted, fontSize = 8.sp)
                                Text("0:20", color = Muted, fontSize = 8.sp)
                                Text("0:30", color = Muted, fontSize = 8.sp)
                            }
                        }
                    }
                }
                Text("The grid guides track start positions in the 30-second arrangement window. It does not time-stretch audio or alter clip trims.",
                    color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Your audio layers", color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("${tracks.size}/8", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                if (tracks.isEmpty()) {
                    Text("Start with a vocal take, beat, instrument, ambience or sound effect.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                } else tracks.forEachIndexed { index, track ->
                    Surface(color = Midnight, shape = RoundedCornerShape(15.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(track.name, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                    Text("Sound ${index + 1}  ·  ${if (track.durationMs > 0) formatMixTime(track.durationMs) else "Length not known"}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(if (previewUri == track.uri && previewPlayer.isPlaying) "PAUSE" else "CLIP PREVIEW", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                                    if (previewUri == track.uri && previewPlayer.isPlaying) previewPlayer.pause()
                                    else {
                                        finalMixSelected = false
                                        previewUri = track.uri
                                        previewPanProcessor.pan = track.pan
                                        previewPanProcessor.gain = track.gain
                                        previewPanProcessor.durationMs = if (track.durationMs > 0L) (track.clipEndMs - track.clipStartMs).coerceAtLeast(1L) else 0L
                                        previewPanProcessor.fadeInMs = track.fadeInMs
                                        previewPanProcessor.fadeOutMs = track.fadeOutMs
                                        previewPanProcessor.lowGainDb = track.lowGainDb
                                        previewPanProcessor.midGainDb = track.midGainDb
                                        previewPanProcessor.highGainDb = track.highGainDb
                                        previewPanProcessor.reverbMix = track.reverbMix
                                        val clipPreview = MediaItem.Builder().setUri(track.uri).apply {
                                            if (track.durationMs > 0L && track.clipEndMs > track.clipStartMs) {
                                                setClippingConfiguration(MediaItem.ClippingConfiguration.Builder()
                                                    .setStartPositionMs(track.clipStartMs).setEndPositionMs(track.clipEndMs).build())
                                            }
                                        }.build()
                                        previewPlayer.setMediaItem(clipPreview)
                                        previewPlayer.volume = 1f
                                        previewPlayer.prepare()
                                        previewPlayer.play()
                                    }
                                }.padding(5.dp))
                                Text("↑", color = if (index > 0) Mint else Muted, modifier = Modifier.clickable(enabled = index > 0) {
                                    val item = tracks.removeAt(index); tracks.add(index - 1, item); exported = null
                                }.padding(4.dp))
                                Text("↓", color = if (index < tracks.lastIndex) Mint else Muted, modifier = Modifier.clickable(enabled = index < tracks.lastIndex) {
                                    val item = tracks.removeAt(index); tracks.add(index + 1, item); exported = null
                                }.padding(4.dp))
                                Text("×", color = Muted, fontSize = 18.sp, modifier = Modifier.clickable {
                                    tracks.removeAt(index)
                                    if (previewUri == track.uri) { previewPlayer.stop(); previewUri = null }
                                    exported = null
                                }.padding(4.dp))
                            }
                            val waveformKey = track.uri.toString()
                            val waveformPeaks = waveformByUri[waveformKey]
                            if (waveformPeaks == null) {
                                Button(
                                    onClick = { waveformRequestUri = waveformKey },
                                    enabled = waveformLoadingUri == null,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)
                                ) {
                                    Text(if (waveformLoadingUri == waveformKey) "DECODING AUDIO WAVEFORM…" else "GENERATE REAL WAVEFORM")
                                }
                            } else {
                                Text("Sound shape · selected part highlighted", color = Mint, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                Canvas(
                                    modifier = Modifier.fillMaxWidth().height(60.dp)
                                        .background(Panel, RoundedCornerShape(8.dp))
                                        .pointerInput(track.uri, track.durationMs) {
                                            var activeHandle: Int? = null
                                            detectHorizontalDragGestures(
                                                onDragStart = { down ->
                                                    val current = tracks.firstOrNull { it.uri == track.uri }
                                                    if (current != null && current.durationMs > 0L) {
                                                        val startX = current.clipStartMs.toFloat() / current.durationMs * size.width
                                                        val endX = current.clipEndMs.toFloat() / current.durationMs * size.width
                                                        val startDistance = kotlin.math.abs(down.x - startX)
                                                        val endDistance = kotlin.math.abs(down.x - endX)
                                                        val hitSlop = 24.dp.toPx()
                                                        activeHandle = when {
                                                            startDistance <= hitSlop && startDistance <= endDistance -> 0
                                                            endDistance <= hitSlop -> 1
                                                            else -> null
                                                        }
                                                    }
                                                },
                                                onHorizontalDrag = { change, _ ->
                                                    val handle = activeHandle
                                                    val currentIndex = tracks.indexOfFirst { it.uri == track.uri }
                                                    val current = tracks.getOrNull(currentIndex)
                                                    if (handle != null && currentIndex >= 0 && current != null && current.durationMs > 0L) {
                                                        change.consume()
                                                        val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                                        val requestedMs = (fraction * current.durationMs).toLong()
                                                        val next = if (handle == 0) {
                                                            StudioAudioClipRangePolicy.moveStart(
                                                                current.clipStartMs, current.clipEndMs, requestedMs, current.durationMs
                                                            )
                                                        } else {
                                                            StudioAudioClipRangePolicy.moveEnd(
                                                                current.clipStartMs, current.clipEndMs, requestedMs, current.durationMs
                                                            )
                                                        }
                                                        val nextClipDurationMs = if (handle == 0) {
                                                            (current.clipEndMs - next).coerceAtLeast(1L)
                                                        } else {
                                                            (next - current.clipStartMs).coerceAtLeast(1L)
                                                        }
                                                        tracks[currentIndex] = if (handle == 0) current.copy(
                                                            clipStartMs = next,
                                                            tempoPoints = StudioTempoAutomationPolicy.retimeForClipDuration(
                                                                current.tempoPoints,
                                                                nextClipDurationMs
                                                            )
                                                        ) else current.copy(
                                                            clipEndMs = next,
                                                            tempoPoints = StudioTempoAutomationPolicy.retimeForClipDuration(
                                                                current.tempoPoints,
                                                                nextClipDurationMs
                                                            )
                                                        )
                                                        exported = null
                                                    }
                                                },
                                                onDragEnd = { activeHandle = null },
                                                onDragCancel = { activeHandle = null }
                                            )
                                        }
                                ) {
                                    val gap = 2.dp.toPx()
                                    val barWidth = ((size.width - gap * (waveformPeaks.size - 1)) / waveformPeaks.size).coerceAtLeast(1f)
                                    val startFraction = if (track.durationMs > 0L) track.clipStartMs.toFloat() / track.durationMs else 0f
                                    val endFraction = if (track.durationMs > 0L) track.clipEndMs.toFloat() / track.durationMs else 1f
                                    waveformPeaks.forEachIndexed { bar, amplitude ->
                                        val fraction = (bar + 0.5f) / waveformPeaks.size
                                        val selected = fraction >= startFraction && fraction <= endFraction
                                        val x = bar * (barWidth + gap) + barWidth / 2f
                                        val halfHeight = (amplitude.coerceIn(0f, 1f) * size.height * 0.40f).coerceAtLeast(1.2f)
                                        drawLine(
                                            color = if (selected) Color(0xFF35D6B0) else Color(0xFF52636D),
                                            start = Offset(x, size.height / 2f - halfHeight),
                                            end = Offset(x, size.height / 2f + halfHeight),
                                            strokeWidth = barWidth.coerceAtLeast(1f),
                                            cap = StrokeCap.Round
                                        )
                                    }
                                    val startX = size.width * startFraction
                                    val endX = size.width * endFraction
                                    drawLine(Color(0xFFFFC857), Offset(startX, 3.dp.toPx()), Offset(startX, size.height - 3.dp.toPx()), 2.dp.toPx())
                                    drawLine(Color(0xFFFFC857), Offset(endX, 3.dp.toPx()), Offset(endX, size.height - 3.dp.toPx()), 2.dp.toPx())
                                    drawCircle(Color(0xFFFFC857), 4.dp.toPx(), Offset(startX, size.height / 2f))
                                    drawCircle(Color(0xFFFFC857), 4.dp.toPx(), Offset(endX, size.height / 2f))
                                }
                                Text("Drag the gold handles to trim your sound, or use the sliders below for more control",
                                    color = Muted, fontSize = 8.sp, lineHeight = 11.sp)
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Mute layer", color = Muted, fontSize = 11.sp)
                                Switch(checked = track.muted, onCheckedChange = {
                                    tracks[index] = track.copy(muted = it); exported = null
                                })
                            }
                            Text("Volume  ·  ${(track.gain * 100).toInt()}%", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Slider(value = track.gain, onValueChange = {
                                tracks[index] = track.copy(gain = it); exported = null
                                if (previewUri == track.uri) previewPanProcessor.gain = it
                            }, valueRange = 0f..1f)
                            val clipDurationMs = if (track.durationMs > 0L) (track.clipEndMs - track.clipStartMs).coerceIn(1L, track.durationMs) else track.durationMs
                            val outputClipDurationMs = StudioTempoAutomationPolicy.outputDurationMs(track.tempoPoints, clipDurationMs)
                            val maxFade = (outputClipDurationMs / 1000f).coerceAtMost(8f)
                            Text("Left / right balance  ·  ${if (track.pan < -0.01f) "Left ${(-track.pan * 100).toInt()}%" else if (track.pan > 0.01f) "Right ${(track.pan * 100).toInt()}%" else "Middle"}", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Slider(value = track.pan, onValueChange = {
                                tracks[index] = track.copy(pan = it); exported = null
                                if (previewUri == track.uri) previewPanProcessor.pan = it
                            }, valueRange = -1f..1f)
                            Text("You can hear this balance in the clip preview and in your saved mix.", color = Muted, fontSize = 8.sp)
                            val trackKey = track.uri.toString()
                            val effectsExpanded = trackKey in expandedTrackEffects
                            Text(
                                if (effectsExpanded) "Hide sound effects  ▴" else "Show sound effects  ▾",
                                color = Mint,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    expandedTrackEffects = if (effectsExpanded) expandedTrackEffects - trackKey else expandedTrackEffects + trackKey
                                }.padding(vertical = 5.dp)
                            )
                            if (effectsExpanded) {
                                Text("Low sounds  ·  ${track.lowGainDb.toInt()} dB", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Slider(value = track.lowGainDb, onValueChange = { tracks[index] = track.copy(lowGainDb = it); exported = null; if (previewUri == track.uri) previewPanProcessor.lowGainDb = it }, valueRange = -12f..12f)
                                Text("Middle sounds  ·  ${track.midGainDb.toInt()} dB", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Slider(value = track.midGainDb, onValueChange = { tracks[index] = track.copy(midGainDb = it); exported = null; if (previewUri == track.uri) previewPanProcessor.midGainDb = it }, valueRange = -12f..12f)
                                Text("High sounds  ·  ${track.highGainDb.toInt()} dB", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Slider(value = track.highGainDb, onValueChange = { tracks[index] = track.copy(highGainDb = it); exported = null; if (previewUri == track.uri) previewPanProcessor.highGainDb = it }, valueRange = -12f..12f)
                                Text("Room echo  ·  ${(track.reverbMix * 100).toInt()}%", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Slider(value = track.reverbMix, onValueChange = { tracks[index] = track.copy(reverbMix = it); exported = null; if (previewUri == track.uri) previewPanProcessor.reverbMix = it }, valueRange = 0f..0.35f)
                                Text("You can hear EQ, room echo, volume, fades and left/right balance while this clip plays. Speed changes now follow your saved tempo curve in this preview and in the finished mix.", color = Muted, fontSize = 8.sp, lineHeight = 12.sp)
                            }
                            if (track.durationMs > 0L) {
                                val minClip = StudioAudioClipRangePolicy.MIN_CLIP_MS.coerceAtMost(track.durationMs)
                                val clipEnd = track.clipEndMs.coerceIn((track.clipStartMs + minClip).coerceAtMost(track.durationMs), track.durationMs)
                                val clipStart = track.clipStartMs.coerceIn(0L, (clipEnd - minClip).coerceAtLeast(0L))
                                Text("CLIP TIMELINE  ·  ${formatMixTime(clipStart)} – ${formatMixTime(clipEnd)}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Surface(color = Panel, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("IN  ${formatMixTime(clipStart)}", color = Gold, fontSize = 8.sp)
                                        Text("▰  AUDIO CLIP  ·  ${formatMixTime(clipEnd - clipStart)}", color = Midnight, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                            modifier = Modifier.background(Mint, RoundedCornerShape(5.dp)).padding(7.dp))
                                        Text("OUT  ${formatMixTime(clipEnd)}", color = Gold, fontSize = 8.sp)
                                    }
                                }
                                Text("TRIM START · ${formatMixTime(clipStart)}", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Slider(value = clipStart.toFloat(), onValueChange = { v ->
                                    val next = StudioAudioClipRangePolicy.moveStart(clipStart, clipEnd, v.toLong(), track.durationMs)
                                    val nextClipDurationMs = (clipEnd - next).coerceAtLeast(1L)
                                    tracks[index] = track.copy(
                                        clipStartMs = next,
                                        tempoPoints = StudioTempoAutomationPolicy.retimeForClipDuration(
                                            track.tempoPoints,
                                            nextClipDurationMs
                                        )
                                    ); exported = null
                                }, valueRange = 0f..(clipEnd - minClip).coerceAtLeast(0L).toFloat(), enabled = track.durationMs > minClip)
                                Text("TRIM END · ${formatMixTime(clipEnd)}", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Slider(value = clipEnd.toFloat(), onValueChange = { v ->
                                    val next = StudioAudioClipRangePolicy.moveEnd(clipStart, clipEnd, v.toLong(), track.durationMs)
                                    val nextClipDurationMs = (next - clipStart).coerceAtLeast(1L)
                                    tracks[index] = track.copy(
                                        clipEndMs = next,
                                        tempoPoints = StudioTempoAutomationPolicy.retimeForClipDuration(
                                            track.tempoPoints,
                                            nextClipDurationMs
                                        )
                                    ); exported = null
                                }, valueRange = (clipStart + minClip).coerceAtMost(track.durationMs).toFloat()..track.durationMs.toFloat(), enabled = track.durationMs > minClip)
                            }
                            Text("TRACK START POSITION · ${formatMixTime(track.startOffsetMs)}", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (currentProject.snapEnabled) "BEAT SNAP ON · ${currentProject.bpm} BPM / ${currentProject.beatDivision} GRID" else "FREE TIMELINE POSITION",
                                color = Muted, fontSize = 8.sp
                            )
                            Slider(value = track.startOffsetMs.toFloat(), onValueChange = { v ->
                                val requested = v.toLong().coerceIn(0L, StudioAudioBeatGridPolicy.MAX_TIMELINE_OFFSET_MS)
                                val position = if (currentProject.snapEnabled) {
                                    StudioAudioBeatGridPolicy.snapOffsetMs(requested, currentProject.bpm, currentProject.beatDivision)
                                } else requested
                                tracks[index] = track.copy(startOffsetMs = position); exported = null
                            }, valueRange = 0f..StudioAudioBeatGridPolicy.MAX_TIMELINE_OFFSET_MS.toFloat())
                            Text("FADE IN / CROSSFADE IN  ·  ${String.format(Locale.US, "%.1f", track.fadeInMs / 1000f)}s", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Slider(value = (track.fadeInMs / 1000f).coerceIn(0f, maxFade), onValueChange = {
                                val nextFade = (it * 1000f).toLong()
                                tracks[index] = track.copy(fadeInMs = nextFade); exported = null
                                if (previewUri == track.uri) previewPanProcessor.fadeInMs = nextFade
                            }, valueRange = 0f..maxFade.coerceAtLeast(0.1f), enabled = track.durationMs > 0L)
                            Text("FADE OUT / CROSSFADE OUT  ·  ${String.format(Locale.US, "%.1f", track.fadeOutMs / 1000f)}s", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Slider(value = (track.fadeOutMs / 1000f).coerceIn(0f, maxFade), onValueChange = {
                                val nextFade = (it * 1000f).toLong()
                                tracks[index] = track.copy(fadeOutMs = nextFade); exported = null
                                if (previewUri == track.uri) previewPanProcessor.fadeOutMs = nextFade
                            }, valueRange = 0f..maxFade.coerceAtLeast(0.1f), enabled = track.durationMs > 0L)
                            Text("EQUAL-POWER CROSSFADE: overlap two tracks, then match the outgoing fade-out and incoming fade-in durations.", color = Muted, fontSize = 8.sp, lineHeight = 12.sp)
                            Text("Change speed while keeping the voice pitch natural", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            val tempoStartSpeed = track.tempoPoints.firstOrNull()?.speed ?: 1f
                            val tempoEndSpeed = track.tempoPoints.lastOrNull()?.speed ?: 1f
                            Text("START SPEED  ·  ${String.format(Locale.US, "%.2f", tempoStartSpeed)}×", color = Mint, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            Slider(
                                value = tempoStartSpeed,
                                onValueChange = { value ->
                                    tracks[index] = track.copy(
                                        tempoPoints = StudioTempoAutomationPolicy.twoPointRamp(value, tempoEndSpeed, clipDurationMs)
                                    )
                                    exported = null
                                },
                                valueRange = StudioTempoAutomationPolicy.MIN_SPEED..StudioTempoAutomationPolicy.MAX_SPEED,
                                steps = 29,
                                enabled = track.durationMs > 0L
                            )
                            Text("END SPEED · FIRST 30 SEC MAX  ·  ${String.format(Locale.US, "%.2f", tempoEndSpeed)}×", color = Mint, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            Slider(
                                value = tempoEndSpeed,
                                onValueChange = { value ->
                                    tracks[index] = track.copy(
                                        tempoPoints = StudioTempoAutomationPolicy.twoPointRamp(tempoStartSpeed, value, clipDurationMs)
                                    )
                                    exported = null
                                },
                                valueRange = StudioTempoAutomationPolicy.MIN_SPEED..StudioTempoAutomationPolicy.MAX_SPEED,
                                steps = 29,
                                enabled = track.durationMs > 0L
                            )
                            if (track.tempoPoints.isNotEmpty()) {
                                Text("RENDERED CLIP  ·  ${formatMixTime(outputClipDurationMs)}", color = Muted, fontSize = 8.sp)
                                Button(
                                    onClick = { tracks[index] = track.copy(tempoPoints = emptyList()); exported = null },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)
                                ) { Text("Reset speed to normal", fontSize = 8.sp) }
                            }
                            Text(
                                if (track.durationMs > 0L) "A fine-grained 20 ms sampled speed curve changes timing while preserving pitch. Automation is bounded to the first 30 seconds; the final speed then holds for the rest of longer clips. Beat-grid BPM remains separate."
                                else "Tempo automation needs readable audio duration metadata.",
                                color = Muted, fontSize = 8.sp, lineHeight = 12.sp
                            )
                            if (track.durationMs <= 0L) Text("Fade controls need readable duration metadata for this file.", color = Muted, fontSize = 9.sp)
                        }
                    }
                }
                Button(onClick = { picker.launch(arrayOf("audio/*")) }, enabled = tracks.size < 8 && !exporting, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight), shape = RoundedCornerShape(13.dp)) {
                    Text("＋  Add audio layer", fontWeight = FontWeight.Bold)
                }
            }
        }
        Button(onClick = {
            val activeTracks = tracks.toList().filterNot { it.muted }
            if (activeTracks.isEmpty()) message = "Unmute at least one track before exporting."
            else {
                previewPlayer.pause()
                finalMixSelected = false
                previewUri = null
                exporting = true; exported = null
                message = "Rendering ${activeTracks.size} track(s) with their own volume and fade envelopes…"
                val temporarySilenceFiles = mutableListOf<File>()
                val sequences = activeTracks.map { track ->
                    val sourceClipDurationMs = if (track.durationMs > 0L) {
                        (track.clipEndMs - track.clipStartMs).coerceAtLeast(1L)
                    } else track.durationMs
                    val outputClipDurationMs = StudioTempoAutomationPolicy.outputDurationMs(
                        track.tempoPoints,
                        sourceClipDurationMs
                    )
                    val effects = Effects(
                        listOf(
                            ToInt16PcmAudioProcessor(),
                            StudioTrackGainProcessor(
                                track.gain,
                                track.pan,
                                outputClipDurationMs,
                                track.fadeInMs.coerceAtMost(outputClipDurationMs),
                                track.fadeOutMs.coerceAtMost(outputClipDurationMs)
                            ),
                            StudioTrackToneProcessor(track.lowGainDb, track.midGainDb, track.highGainDb, track.reverbMix)
                        ),
                        emptyList()
                    )
                    val sourceMediaItem = MediaItem.Builder().setUri(track.uri).apply {
                        if (track.durationMs > 0L && track.clipEndMs > track.clipStartMs) {
                            setClippingConfiguration(MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(track.clipStartMs).setEndPositionMs(track.clipEndMs).build())
                        }
                    }.build()
                    val itemBuilder = EditedMediaItem.Builder(sourceMediaItem).setEffects(effects)
                    if (track.tempoPoints.isNotEmpty()) {
                        itemBuilder.setSpeed(
                            StudioTempoAutomationPolicy.speedParameters(
                                track.tempoPoints,
                                sourceClipDurationMs
                            )
                        )
                    }
                    val item = itemBuilder.build()
                    val sequenceItems = if (track.startOffsetMs > 0L) {
                        val silence = createStudioTimelineSilence(context, track.startOffsetMs)
                        temporarySilenceFiles += silence
                        listOf(EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(silence))).build(), item)
                    } else listOf(item)
                    EditedMediaItemSequence.Builder(sequenceItems).build()
                }
                val composition = Composition.Builder(sequences).build()
                val output = File(File(context.filesDir, "studio-exports").apply { mkdirs() }, "NeaRer_Mix_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}.m4a")
                val transformer = Transformer.Builder(context).setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            temporarySilenceFiles.forEach { it.delete() }
                            exportValidationScope.launch {
                                val inspection = withContext(Dispatchers.IO) {
                                    runCatching { inspectStudioAudioExport(output) }.getOrNull()
                                }
                                val usableOutput = StudioAudioExportPolicy.hasUsableOutput(
                                    fileExists = output.exists(),
                                    fileLengthBytes = output.length(),
                                    hasAudioTrack = inspection?.hasAudioTrack == true,
                                    durationMs = inspection?.durationMs ?: 0L
                                )
                                exporting = false
                                exported = output.takeIf { usableOutput }
                                if (usableOutput) {
                                    message = "Mix rendered and checked · ${output.length() / 1024L} KB · ${formatMixTime(inspection!!.durationMs)}. Original recordings and source tracks remain untouched."
                                } else {
                                    output.delete()
                                    message = "The render completed but failed audio-file verification (missing audio track, unreadable duration or empty output). Please try again."
                                }
                            }
                        }
                        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                            exporting = false
                            temporarySilenceFiles.forEach { it.delete() }
                            output.delete()
                            message = "This mix could not be rendered on this device: ${exportException.message ?: "encoder or source format not supported"}"
                        }
                    }).build()
                runCatching { transformer.start(composition, output.absolutePath) }.onFailure {
                    exporting = false; temporarySilenceFiles.forEach { it.delete() }; output.delete()
                    message = "Could not start the mix: ${it.message ?: "unknown error"}"
                }
            }
        }, enabled = !exporting && tracks.any { !it.muted }, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight), shape = RoundedCornerShape(14.dp)) {
            Text(if (exporting) "Saving your mix…" else "Save finished mix", fontWeight = FontWeight.Bold)
        }
        Text(message, color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
        exported?.let { file ->
            Button(onClick = {
                runCatching {
                    if (finalMixSelected && previewPlayer.isPlaying) {
                        previewPlayer.pause()
                    } else {
                        finalMixSelected = true
                        previewUri = null
                        previewPanProcessor.pan = 0f
                        previewPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                        previewPlayer.volume = 1f
                        previewPlayer.prepare()
                        previewPlayer.play()
                    }
                }.onFailure { message = "Could not play the rendered mix: ${it.message ?: "playback unavailable"}" }
            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)) {
                Text(if (finalMixSelected && finalMixPlaying) "PAUSE FINAL MIX" else "▶  PLAY FINAL MIX")
            }
            Button(onClick = {
                runCatching {
                    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("audio/mp4")
                        .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share NeaRer mix"))
                }.onFailure { message = "Could not share the mix: ${it.message}" }
            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)) {
                Text("Share finished mix")
            }
        }
        Text("Each named project saves its own tempo automation, beat grid, snap preference, clip trims, start positions and mix controls locally. Tempo automation uses pitch-preserving speed changes on individual tracks; beat-grid BPM still controls placement snapping only. Export leaves original source files untouched.", color = Muted, fontSize = 10.sp, lineHeight = 16.sp)
    }
}

/** Creates a bounded stereo PCM silence clip used to place a track later on the mix timeline. */
private fun createStudioTimelineSilence(context: android.content.Context, durationMs: Long): File {
    val safeDuration = durationMs.coerceIn(1L, 30_000L)
    val sampleRate = 48_000
    val channels = 2
    val bitsPerSample = 16
    val dataSize = (sampleRate.toLong() * channels * (bitsPerSample / 8) * safeDuration / 1_000L).toInt()
    val output = File(File(context.cacheDir, "studio-timeline").apply { mkdirs() }, "silence_${safeDuration}_${System.nanoTime()}.wav")
    java.io.FileOutputStream(output).use { stream ->
        fun ascii(value: String) { stream.write(value.toByteArray(Charsets.US_ASCII)) }
        fun le(value: Int, bytes: Int) { repeat(bytes) { stream.write((value ushr (it * 8)) and 0xff) } }
        ascii("RIFF"); le(36 + dataSize, 4); ascii("WAVE")
        ascii("fmt "); le(16, 4); le(1, 2); le(channels, 2)
        le(sampleRate, 4); le(sampleRate * channels * bitsPerSample / 8, 4)
        le(channels * bitsPerSample / 8, 2); le(bitsPerSample, 2)
        ascii("data"); le(dataSize, 4)
        val silence = ByteArray(16 * 1024)
        var remaining = dataSize
        while (remaining > 0) { val count = minOf(remaining, silence.size); stream.write(silence, 0, count); remaining -= count }
    }
    return output
}

private fun readStudioAudioDuration(context: android.content.Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    } catch (_: Exception) {
        0L
    } finally {
        runCatching { retriever.release() }
    }
}

private data class StudioAudioExportInspection(
    val hasAudioTrack: Boolean,
    val durationMs: Long
)

/** Verifies the completed container is readable and actually contains an audio track. */
private fun inspectStudioAudioExport(file: File): StudioAudioExportInspection {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.absolutePath)
        StudioAudioExportInspection(
            hasAudioTrack = StudioAudioExportPolicy.metadataReportsAudioTrack(
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
            ),
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        )
    } finally {
        runCatching { retriever.release() }
    }
}

private fun formatMixTime(milliseconds: Long): String {
    val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", seconds / 60L, seconds % 60L)
}
