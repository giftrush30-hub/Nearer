package com.nearer.app

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
    onSend: (Uri) -> Boolean,
    modifier: Modifier = Modifier,
    successMessage: String = "Voice note handed to NeaRer’s transfer service."
) {
    val context = LocalContext.current
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var previewFile by remember { mutableStateOf<File?>(null) }
    var recording by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableStateOf(0) }
    var notice by remember { mutableStateOf("") }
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

    fun stopAndPreview() {
        val active = recorder
        val file = recordingFile
        recorder = null
        recordingFile = null
        recording = false
        val stopped = runCatching { active?.stop(); active != null }.getOrDefault(false)
        runCatching { active?.release() }
        if (!stopped || file == null || !file.exists()) {
            file?.delete()
            notice = "The recording could not be finalised. Please try again."
            return
        }
        val descriptor = VoiceNotePolicy.create(
            fileName = file.name,
            mimeType = "audio/mp4",
            durationMillis = elapsedSeconds.coerceAtLeast(1) * 1_000L,
            byteCount = file.length()
        )
        if (descriptor == null) {
            file.delete()
            notice = "That voice note was empty or too long. Please record again."
            return
        }
        previewFile?.takeIf { it != file }?.delete()
        previewFile = file
        notice = "Listen to your voice note before sending."
    }

    fun sendPreview() {
        val file = previewFile ?: return
        val uri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        }.getOrNull()
        if (uri == null) {
            notice = "NeaRer could not prepare the voice note for sharing."
            return
        }
        val accepted = runCatching { onSend(uri) }.getOrDefault(false)
        if (!accepted) {
            notice = "NeaRer could not add this voice note to the sending queue. Your preview is still available."
            return
        }
        previewFile = null
        notice = successMessage
    }

    fun discardPreview() {
        previewFile?.delete()
        previewFile = null
        notice = "Voice note discarded."
    }

    fun startRecording() {
        if (!enabled || recording) return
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
            recording = true
            notice = "Recording… tap Stop & send when ready."
        }.onFailure {
            runCatching { created?.release() }
            file.delete()
            recorder = null
            recordingFile = null
            recording = false
            notice = "Could not start recording. Check microphone access and try again."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else notice = "Microphone permission is required for voice notes."
    }

    LaunchedEffect(recording) {
        while (recording) {
            delay(1_000)
            if (elapsedSeconds + 1 >= (VoiceNotePolicy.MAX_DURATION_MILLIS / 1_000L).toInt()) {
                stopAndPreview()
            } else {
                elapsedSeconds += 1
            }
        }
    }

    val lifecycleOwner = context as? LifecycleOwner
    // Lifecycle observers are long-lived; read the latest Compose state rather
    // than the values captured when this effect was first installed.
    val latestRecorder by androidx.compose.runtime.rememberUpdatedState(recorder)
    val latestRecordingFile by androidx.compose.runtime.rememberUpdatedState(recordingFile)
    val latestPreviewFile by androidx.compose.runtime.rememberUpdatedState(previewFile)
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
            latestPreviewFile?.delete()
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(
                onClick = {
                    if (recording) stopAndPreview()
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
                Text(
                    if (recording) "■ Stop & preview · ${elapsedSeconds / 60}:${(elapsedSeconds % 60).toString().padStart(2, '0')}" else "● Voice",
                    fontSize = 11.sp
                )
            }
            if (recording) {
                Button(
                    onClick = { discardRecording(); notice = "Voice recording cancelled." },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF633D4B), contentColor = White)
                ) { Text("×", fontSize = 12.sp) }
            }
        }
        previewFile?.let { file ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("VOICE NOTE PREVIEW · ${elapsedSeconds / 60}:${(elapsedSeconds % 60).toString().padStart(2, '0')}", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                InlineVoiceNotePlayer(file)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { sendPreview() },
                        enabled = enabled,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
                    ) { Text("Send voice note", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { discardPreview() }) {
                        Text("Discard", color = Muted, fontSize = 11.sp)
                    }
                }
            }
        }
        if (notice.isNotBlank()) {
            Text(notice, color = if (recording) Gold else Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
internal fun InlineVoiceNotePlayer(file: File) {
    var player by remember(file.absolutePath) { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember(file.absolutePath) { mutableStateOf(false) }
    var loading by remember(file.absolutePath) { mutableStateOf(false) }
    var prepared by remember(file.absolutePath) { mutableStateOf(false) }
    var playbackSpeed by remember(file.absolutePath) { mutableStateOf(1f) }
    var durationMs by remember(file.absolutePath) { mutableStateOf(0) }
    var positionMs by remember(file.absolutePath) { mutableStateOf(0) }
    var dragging by remember(file.absolutePath) { mutableStateOf(false) }
    var playbackError by remember(file.absolutePath) { mutableStateOf(false) }

    DisposableEffect(file.absolutePath) {
        onDispose {
            runCatching { player?.release() }
            player = null
        }
    }

    LaunchedEffect(player, prepared, playing, dragging) {
        while (prepared && playing && !dragging) {
            val active = player
            if (active == null) break
            positionMs = runCatching { active.currentPosition }.getOrDefault(positionMs)
            delay(250)
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Button(
            onClick = {
                if (loading) {
                    // Prevent duplicate preparation while the local file opens.
                } else if (playing) {
                    runCatching { player?.pause() }
                    playing = false
                } else if (prepared && player != null) {
                    runCatching {
                        player?.let { active ->
                            active.playbackParams = active.playbackParams.setSpeed(playbackSpeed)
                            active.start()
                        }
                        playing = true
                    }.onFailure { playing = false }
                } else {
                    loading = true
                    playbackError = false
                    runCatching {
                        player = MediaPlayer().apply {
                            setDataSource(file.absolutePath)
                            setOnPreparedListener { ready ->
                                durationMs = ready.duration.coerceAtLeast(0)
                                positionMs = 0
                                prepared = true
                                loading = false
                                runCatching { ready.playbackParams = ready.playbackParams.setSpeed(playbackSpeed) }
                                ready.start()
                                playing = true
                            }
                            setOnCompletionListener { completed ->
                                playing = false
                                positionMs = 0
                                runCatching { completed.seekTo(0) }
                            }
                            setOnErrorListener { failed, _, _ ->
                                loading = false
                                playing = false
                                prepared = false
                                playbackError = true
                                runCatching { failed.release() }
                                player = null
                                true
                            }
                            prepareAsync()
                        }
                    }.onFailure {
                        loading = false
                        playing = false
                        prepared = false
                        playbackError = true
                        runCatching { player?.release() }
                        player = null
                    }
                }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NeaRerPalette.RaisedPanel,
                contentColor = NeaRerPalette.Mint
            )
        ) {
            Text(
                when { loading -> "Loading…"; playing -> "Pause"; else -> "▶ Play" },
                fontSize = 10.sp
            )
        }
        TextButton(
            enabled = prepared && durationMs > 0,
            onClick = {
                playbackSpeed = when (playbackSpeed) { 1f -> 1.5f; 1.5f -> 2f; else -> 1f }
                player?.let { active ->
                    runCatching { active.playbackParams = active.playbackParams.setSpeed(playbackSpeed) }
                }
            }
        ) {
            Text("${playbackSpeed}x", color = NeaRerPalette.Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
    if (prepared && durationMs > 0) {
        androidx.compose.material3.Slider(
            value = positionMs.coerceIn(0, durationMs).toFloat(),
            onValueChange = { value ->
                dragging = true
                positionMs = value.toInt().coerceIn(0, durationMs)
            },
            onValueChangeFinished = {
                runCatching { player?.seekTo(positionMs) }
                dragging = false
            },
            valueRange = 0f..durationMs.toFloat(),
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            "${formatVoiceNoteTime(positionMs)} / ${formatVoiceNoteTime(durationMs)}",
            color = NeaRerPalette.TextMuted,
            fontSize = 9.sp
        )
    }
    if (playbackError) {
        Text("This audio could not be played. Try again.", color = Color(0xFFE6A0A0), fontSize = 9.sp)
    }
}

private fun formatVoiceNoteTime(milliseconds: Int): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0) / 1_000)
    return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
}
