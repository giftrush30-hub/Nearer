package com.nearer.app

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.delay
import java.io.File

@Composable
internal fun VoiceNoteComposer(
    enabled: Boolean,
    onSend: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var reviewFile by remember { mutableStateOf<File?>(null) }
    var recorderPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var recording by remember { mutableStateOf(false) }
    var previewPlaying by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableStateOf(0) }
    val waveformSamples = remember { androidx.compose.runtime.mutableStateListOf<Float>() }
    var previewPositionMs by remember { mutableStateOf(0) }
    var previewDurationMs by remember { mutableStateOf(0) }
    var reviewDurationMs by remember { mutableStateOf(0L) }
    var previewSpeedIndex by remember { mutableStateOf(0) }
    val previewSpeeds = listOf(1.0f, 1.5f, 2.0f)
    var notice by remember { mutableStateOf("") }

    fun releasePreview() {
        runCatching { recorderPlayer?.stop() }
        runCatching { recorderPlayer?.release() }
        recorderPlayer = null
        previewPlaying = false
        previewPositionMs = 0
        previewDurationMs = 0
    }

    fun discardRecording() {
        val active = recorder
        val file = recordingFile
        recorder = null
        recordingFile = null
        recording = false
        runCatching { active?.stop() }
        runCatching { active?.release() }
        file?.delete()
    }

    fun discardReview() {
        releasePreview()
        reviewFile?.delete()
        reviewFile = null
        elapsedSeconds = 0
        reviewDurationMs = 0L
        waveformSamples.clear()
    }

    fun finishRecordingForReview() {
        val active = recorder
        val file = recordingFile
        recorder = null
        recordingFile = null
        recording = false
        val stopped = runCatching { active?.stop(); active != null }.getOrDefault(false)
        runCatching { active?.release() }
        if (!stopped || file == null || !file.exists()) {
            file?.delete()
            notice = "The recording could not be saved. Please try again."
            return
        }
        val mediaDurationMs = runCatching {
            MediaMetadataRetriever().let { retriever ->
                try {
                    retriever.setDataSource(file.absolutePath)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                } finally {
                    retriever.release()
                }
            }
        }.getOrNull()?.takeIf { it > 0L }
        val actualDurationMs = mediaDurationMs ?: elapsedSeconds.coerceAtLeast(1) * 1_000L
        reviewDurationMs = actualDurationMs
        elapsedSeconds = ((actualDurationMs + 999L) / 1_000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val descriptor = VoiceNotePolicy.create(
            fileName = file.name,
            mimeType = "audio/mp4",
            durationMillis = actualDurationMs,
            byteCount = file.length()
        )
        if (descriptor == null) {
            file.delete()
            notice = "That voice note was empty or too long. Please record again."
            return
        }
        reviewFile = file
        notice = "Listen first · ${actualDurationMs / 1000}s. You can send it or record again."
    }

    fun sendReviewedRecording() {
        val file = reviewFile ?: return
        val uri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        }.getOrNull()
        if (uri == null) {
            notice = "NeaRer could not prepare the voice note for sharing."
            return
        }
        releasePreview()
        reviewFile = null
        onSend(uri)
        notice = "Voice note added to the nearby file transfer."
    }

    fun startRecording() {
        if (!enabled || recording || reviewFile != null) return
        val folder = File(context.filesDir, "voice-notes")
        if (!folder.exists() && !folder.mkdirs()) {
            notice = "NeaRer could not create the voice-note folder."
            return
        }
        val file = File(folder, "NeaRer_Voice_${System.currentTimeMillis()}.m4a")
        var created: MediaRecorder? = null
        runCatching {
            created = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            created?.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44_100)
                setAudioEncodingBitRate(96_000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = created
            recordingFile = file
            elapsedSeconds = 0
            waveformSamples.clear()
            recording = true
            notice = "Recording… stop when you are ready to listen."
        }.onFailure {
            runCatching { created?.release() }
            file.delete()
            recorder = null
            recordingFile = null
            recording = false
            notice = "Could not start recording. Check microphone access and try again."
        }
    }

    fun togglePreview() {
        val file = reviewFile ?: return
        runCatching {
            if (previewPlaying) {
                recorderPlayer?.pause()
                previewPlaying = false
            } else {
                if (recorderPlayer == null) {
                    recorderPlayer = MediaPlayer().apply {
                        setDataSource(file.absolutePath)
                        setOnCompletionListener {
                            previewPlaying = false
                            previewPositionMs = 0
                            runCatching { it.seekTo(0) }
                        }
                        prepare()
                    }
                    previewDurationMs = recorderPlayer?.duration ?: 0
                }
                recorderPlayer?.setPlaybackParams(PlaybackParams().setSpeed(previewSpeeds[previewSpeedIndex]))
                recorderPlayer?.start()
                previewPlaying = true
            }
        }.onFailure {
            releasePreview()
            notice = "NeaRer could not play this recording. You can record it again."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else notice = "Microphone permission is needed for voice notes."
    }

    LaunchedEffect(previewPlaying) {
        while (previewPlaying) {
            delay(250)
            previewPositionMs = runCatching { recorderPlayer?.currentPosition ?: 0 }.getOrDefault(0)
        }
    }

    LaunchedEffect(recording) {
        while (recording) {
            delay(1_000)
            if (elapsedSeconds + 1 >= (VoiceNotePolicy.MAX_DURATION_MILLIS / 1_000L).toInt()) {
                finishRecordingForReview()
            } else {
                elapsedSeconds += 1
            }
        }
    }

    LaunchedEffect(recording) {
        while (recording) {
            delay(120)
            val amplitude = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
            val updatedSamples = VoiceNoteWaveformPolicy.append(waveformSamples.toList(), VoiceNoteWaveformPolicy.normalizeAmplitude(amplitude))
            waveformSamples.clear()
            waveformSamples.addAll(updatedSamples)
        }
    }

    val lifecycleOwner = context as? LifecycleOwner
    val latestRecorder by androidx.compose.runtime.rememberUpdatedState(recorder)
    val latestRecordingFile by androidx.compose.runtime.rememberUpdatedState(recordingFile)
    val latestRecording by androidx.compose.runtime.rememberUpdatedState(recording)
    DisposableEffect(lifecycleOwner) {
        fun cancelActiveRecording() {
            if (!latestRecording) return
            val active = latestRecorder
            val file = latestRecordingFile
            recorder = null
            recordingFile = null
            recording = false
            runCatching { active?.stop() }
            runCatching { active?.release() }
            file?.delete()
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && latestRecording) {
                cancelActiveRecording()
                notice = "Recording cancelled when NeaRer went into the background."
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose {
            lifecycleOwner?.lifecycle?.removeObserver(observer)
            cancelActiveRecording()
            releasePreview()
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (reviewFile != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Button(
                    onClick = ::togglePreview,
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.AccentBlue, contentColor = White)
                ) { Text(if (previewPlaying) "Pause preview" else "▶ Listen", fontSize = 11.sp) }
                Button(
                    onClick = ::sendReviewedRecording,
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
                ) { Text("Send voice note", fontSize = 11.sp) }
                Button(
                    onClick = { discardReview(); notice = "Recording discarded." },
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF633D4B), contentColor = White)
                ) { Text("Delete", fontSize = 11.sp) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Voice note · ${VoiceNoteWaveformPolicy.formatDuration(reviewDurationMs)}", color = Gold, fontSize = 10.sp, modifier = Modifier.weight(1f))
                Button(onClick = {
                    previewSpeedIndex = (previewSpeedIndex + 1) % previewSpeeds.size
                    runCatching { recorderPlayer?.setPlaybackParams(PlaybackParams().setSpeed(previewSpeeds[previewSpeedIndex])) }
                }) { Text("${previewSpeeds[previewSpeedIndex]}×", fontSize = 10.sp) }
            }
            VoiceNoteWaveform(waveformSamples)
            if (previewDurationMs > 0) {
                Slider(
                    value = (previewPositionMs.toFloat() / previewDurationMs).coerceIn(0f, 1f),
                    onValueChange = { fraction ->
                        previewPositionMs = (fraction * previewDurationMs).toInt()
                        runCatching { recorderPlayer?.seekTo(previewPositionMs) }
                    }
                )
                Text("Review before sending", color = Muted, fontSize = 9.sp)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(
                    onClick = {
                        if (recording) finishRecordingForReview()
                        else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRecording()
                        else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    enabled = enabled,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (recording) Gold else NeaRerPalette.AccentBlue,
                        contentColor = if (recording) Midnight else White
                    )
                ) {
                    Text(if (recording) "■ Stop · ${elapsedSeconds / 60}:${(elapsedSeconds % 60).toString().padStart(2, '0')}" else "● Voice", fontSize = 11.sp)
                }
                if (recording) {
                    Button(
                        onClick = { discardRecording(); notice = "Voice recording cancelled." },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF633D4B), contentColor = White)
                    ) { Text("Cancel", fontSize = 11.sp) }
                }
            }
        }
        if (recording) VoiceNoteWaveform(waveformSamples)
        if (notice.isNotBlank()) {
            Text(notice, color = if (recording || reviewFile != null) Gold else Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
internal fun InlineVoiceNotePlayer(file: File) {
    var player by remember(file.absolutePath) { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember(file.absolutePath) { mutableStateOf(false) }
    var positionMs by remember(file.absolutePath) { mutableStateOf(0) }
    var durationMs by remember(file.absolutePath) { mutableStateOf(0) }
    var speedIndex by remember(file.absolutePath) { mutableStateOf(0) }
    val speeds = listOf(1.0f, 1.5f, 2.0f)

    LaunchedEffect(playing, player) {
        while (playing) {
            delay(250)
            positionMs = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
        }
    }

    DisposableEffect(file.absolutePath) {
        onDispose { runCatching { player?.release() }; player = null }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Button(
                onClick = {
                    if (playing) {
                        runCatching { player?.pause() }
                        playing = false
                    } else {
                        runCatching {
                            if (player == null) {
                                player = MediaPlayer().apply {
                                    setDataSource(file.absolutePath)
                                    setOnCompletionListener {
                                        playing = false
                                        positionMs = 0
                                        runCatching { it.seekTo(0) }
                                    }
                                    prepare()
                                }
                                durationMs = player?.duration ?: 0
                            }
                            player?.setPlaybackParams(PlaybackParams().setSpeed(speeds[speedIndex]))
                            player?.start()
                            playing = true
                        }.onFailure { playing = false }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.RaisedPanel, contentColor = NeaRerPalette.Mint)
            ) { Text(if (playing) "Pause" else "Play", fontSize = 10.sp) }
            Button(
                onClick = {
                    speedIndex = (speedIndex + 1) % speeds.size
                    runCatching { player?.setPlaybackParams(PlaybackParams().setSpeed(speeds[speedIndex])) }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.RaisedPanel, contentColor = Gold)
            ) { Text("${speeds[speedIndex]}×", fontSize = 10.sp) }
        }
        if (durationMs > 0) {
            Slider(
                value = (positionMs.toFloat() / durationMs).coerceIn(0f, 1f),
                onValueChange = { fraction ->
                    positionMs = (fraction * durationMs).toInt()
                    runCatching { player?.seekTo(positionMs) }
                }
            )
            Text(
                "${VoiceNoteWaveformPolicy.formatDuration(positionMs.toLong())} / ${VoiceNoteWaveformPolicy.formatDuration(durationMs.toLong())}",
                color = Muted,
                fontSize = 9.sp
            )
        }
    }
}


@Composable
internal fun VoiceNoteWaveform(samples: List<Float>) {
    Row(
        modifier = Modifier.fillMaxWidth().height(30.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        val visible = samples.takeLast(36)
        val padding = (36 - visible.size).coerceAtLeast(0)
        repeat(padding) {
            Box(Modifier.width(3.dp).height(3.dp).background(Muted.copy(alpha = 0.35f), RoundedCornerShape(2.dp)))
        }
        visible.forEach { level ->
            Box(
                Modifier.width(3.dp)
                    .height((4f + level.coerceIn(0.04f, 1f) * 24f).dp)
                    .background(Gold, RoundedCornerShape(2.dp))
            )
        }
    }
}
