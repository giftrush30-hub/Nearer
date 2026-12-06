package com.nearer.app

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

@Composable
internal fun ScannerPulseCheck(onClose: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var permission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var view by remember { mutableStateOf<PreviewView?>(null) }
    var message by remember { mutableStateOf("Rest your hand. Gently cover the rear camera lens with your fingertip.") }
    var estimate by remember { mutableStateOf<ScannerPulseEstimate?>(null) }
    var cameraReady by remember { mutableStateOf(false) }
    var savedPulseNote by remember { mutableStateOf(false) }
    val healthRecordStore = remember(context) { ScannerHealthRecordStore(File(context.filesDir, "health-records")) }
    val executor: ExecutorService = remember { Executors.newSingleThreadExecutor() }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permission = it }
    val analyzer = remember { ScannerPulseFrameAnalyzer(onEstimate = { result ->
        Handler(Looper.getMainLooper()).post {
            estimate = result
            message = when (result.quality) {
                ScannerPulseQuality.ESTIMATE_ONLY -> "A rough pulse estimate is ready. Keep still and repeat to check consistency."
                ScannerPulseQuality.TOO_SHORT -> "Keep your fingertip in place a little longer."
                ScannerPulseQuality.TOO_NOISY -> "The signal is unclear. Relax your hand and try again."
                ScannerPulseQuality.POOR_SIGNAL -> "We cannot read a steady signal. Adjust your fingertip gently."
            }
        }
    }) }
    LaunchedEffect(Unit) { if (!permission) permissionLauncher.launch(Manifest.permission.CAMERA) }
    DisposableEffect(permission, view, owner) {
        if (!permission || view == null) onDispose { }
        else {
            val future = ProcessCameraProvider.getInstance(context)
            var provider: ProcessCameraProvider? = null
            var active = true
            val preview = Preview.Builder().build()
            val analysis = ScannerPulseFrameAnalyzer.createAnalysisUseCase()
            analysis.setAnalyzer(executor, analyzer)
            future.addListener({
                if (!active) return@addListener
                runCatching {
                    provider = future.get()
                    preview.setSurfaceProvider(view?.surfaceProvider)
                    val camera = provider!!.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                    if (camera.cameraInfo.hasFlashUnit()) {
                        camera.cameraControl.enableTorch(true)
                        cameraReady = true
                    } else {
                        cameraReady = false
                        message = "This camera has no flash. Pulse capture needs a supported flash, so use the manual check instead."
                    }
                }.onFailure { message = "The rear camera could not start. Please close and try again." }
            }, ContextCompat.getMainExecutor(context))
            onDispose {
                active = false
                runCatching { provider?.unbind(preview, analysis) }
                analysis.clearAnalyzer()
                runCatching { provider?.unbindAll() }
                cameraReady = false
            }
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("CAMERA PULSE CHECK", color = NeaRerPalette.Gold, fontSize = 11.sp)
            Text("A gentle fingertip check", color = NeaRerPalette.TextPrimary, fontSize = 23.sp)
            Text("Rest for a few minutes first. Place your fingertip lightly over the rear camera and flash. Do not press hard. Remove your finger if it feels hot or uncomfortable.", color = NeaRerPalette.TextMuted, fontSize = 13.sp)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                AndroidView(factory = { PreviewView(it).also { v -> v.scaleType = PreviewView.ScaleType.FILL_CENTER; view = v } }, modifier = Modifier.fillMaxSize())
                Surface(color = NeaRerPalette.Midnight.copy(alpha = 0.78f), shape = RoundedCornerShape(14.dp)) {
                    Text("Cover the camera lens gently", color = NeaRerPalette.TextPrimary, modifier = Modifier.padding(14.dp))
                }
            }
            if (!permission) {
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("ALLOW CAMERA") }
            }
            Text(message, color = NeaRerPalette.Mint, fontSize = 13.sp)
            estimate?.beatsPerMinute?.let { bpm ->
                Text("Rough estimate: $bpm beats per minute", color = NeaRerPalette.Gold, fontSize = 22.sp)
                Text("This is experimental and not a medical reading. It is not an ECG and cannot check blood pressure or oxygen.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                Button(onClick = {
                    savedPulseNote = healthRecordStore.save(ScannerHealthRecord(
                        examination = "Experimental camera pulse estimate",
                        notes = "$bpm beats per minute",
                        observations = "Estimated from a short fingertip camera signal. Not clinically validated and not a diagnosis."
                    ))
                    message = if (savedPulseNote) "Estimate saved privately in your health notes." else "Could not save this estimate."
                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("SAVE ESTIMATE PRIVATELY") }
            }
            Button(onClick = { analyzer.reset(); estimate = null; message = "Measuring again. Keep still and cover the lens gently." }, enabled = cameraReady, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("TRY AGAIN") }
            Button(onClick = onClose, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("CLOSE") }
        }
    }
    DisposableEffect(Unit) { onDispose { executor.shutdown(); runCatching { context.getSystemService(android.content.Context.CAMERA_SERVICE) } } }
}

@Composable
internal fun ScannerHealthAudioCheck(onClose: () -> Unit) {
    val context = LocalContext.current
    var permission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    var recording by remember { mutableStateOf(false) }
    var recordingLimitReached by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Record a short cough or voice sample only if you are comfortable.") }
    var keptMediaId by remember { mutableStateOf<String?>(null) }
    var savedAudio by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    val mediaStore = remember(context) { ScannerHealthPrivateMediaStore(File(context.filesDir, "health-private-media")) }
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var playbackFile by remember { mutableStateOf<File?>(null) }
    var recorder by remember { mutableStateOf<ScannerHealthAudioRecorder?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permission = it }
    LaunchedEffect(Unit) { savedAudio = mediaStore.list().filter { it.second == "cough-voice" }; if (!permission) permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
    DisposableEffect(recorder) { onDispose { recorder?.cancel() } }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { activePlayer?.stop() }
            activePlayer?.release()
            activePlayer = null
            playbackFile?.delete()
            playbackFile = null
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("COUGH & VOICE RECORDING", color = NeaRerPalette.Gold, fontSize = 11.sp)
            Text("Record only what you choose", color = NeaRerPalette.TextPrimary, fontSize = 23.sp)
            Text("This records sound from your phone microphone. It does not identify an illness. Your recording stays on this phone only if you choose to keep it.", color = NeaRerPalette.TextMuted, fontSize = 13.sp)
            Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (recording) "Recording now — finish within 20 seconds" else "Ready when you are", color = NeaRerPalette.Gold, fontSize = 16.sp)
                    Text(message, color = NeaRerPalette.TextPrimary, fontSize = 13.sp)
                    if (!recording && !recordingLimitReached) {
                        Button(onClick = {
                            val engine = ScannerHealthAudioRecorder(context) {
                                Handler(Looper.getMainLooper()).post {
                                    recording = false
                                    recordingLimitReached = true
                                    message = "The 20-second recording limit was reached. Choose whether to keep or discard it."
                                }
                            }
                            if (engine.start("cough-voice")) { recorder = engine; recording = true; recordingLimitReached = false; message = "Recording started. Speak normally or record one natural cough. It will stop automatically after 20 seconds." }
                            else message = "The microphone could not start. Check microphone permission and try again."
                        }, enabled = permission && keptMediaId == null, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("START RECORDING") }
                    } else {
                        if (recording) {
                            Button(onClick = {
                                val file = recorder?.finish(keep = false)
                                recorder = null; recording = false; recordingLimitReached = false
                                file?.delete()
                                message = "Recording discarded. Nothing was kept."
                            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("DISCARD RECORDING") }
                        }
                        Button(onClick = {
                            val file = recorder?.finish(keep = true)
                            recorder = null; recording = false; recordingLimitReached = false
                            if (file != null && ScannerHealthAudioRules.acceptableDuration(file.length() * 8L / 96L)) {
                                val saved = mediaStore.save(file, "cough-voice")
                                file.delete()
                                if (saved != null) {
                                    keptMediaId = saved
                                    savedAudio = mediaStore.list().filter { it.second == "cough-voice" }
                                    message = "Saved encrypted on this phone. You can delete it below."
                                } else message = "Could not save securely. The recording was discarded."
                            } else { file?.delete(); message = "That recording was too short or incomplete, so it was discarded." }
                        }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("KEEP THIS RECORDING") }
                    }
                    keptMediaId?.let { id ->
                        Button(onClick = { mediaStore.delete(id); keptMediaId = null; savedAudio = mediaStore.list().filter { it.second == "cough-voice" }; message = "Saved recording deleted." }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("DELETE SAVED RECORDING") }
                    }
                    if (activePlayer != null) {
                        Button(onClick = {
                            runCatching { activePlayer?.stop() }
                            activePlayer?.release()
                            activePlayer = null
                            playbackFile?.delete()
                            playbackFile = null
                            message = "Playback stopped."
                        }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("STOP PLAYBACK") }
                    }
                    savedAudio.forEach { item ->
                        Text("Encrypted audio record: ${item.first.take(8)}…", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                        Button(onClick = {
                            runCatching { activePlayer?.stop() }
                            activePlayer?.release()
                            activePlayer = null
                            playbackFile?.delete()
                            playbackFile = mediaStore.decryptToCache(item.first, context.cacheDir)
                            val preview = playbackFile
                            if (preview == null) {
                                message = "This recording could not be opened securely."
                            } else {
                                val player = MediaPlayer()
                                runCatching {
                                    player.setDataSource(preview.absolutePath)
                                    player.setOnCompletionListener {
                                        it.release()
                                        activePlayer = null
                                        playbackFile?.delete()
                                        playbackFile = null
                                        message = "Playback finished."
                                    }
                                    player.prepare()
                                    player.start()
                                    activePlayer = player
                                    message = "Playing your private recording on this phone."
                                }.onFailure {
                                    player.release()
                                    preview.delete()
                                    playbackFile = null
                                    message = "This recording could not be played."
                                }
                            }
                        }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("PLAY RECORDING") }
                        Button(onClick = {
                            if (activePlayer != null && playbackFile?.name?.contains(item.first) == true) {
                                runCatching { activePlayer?.stop() }
                                activePlayer?.release()
                                activePlayer = null
                                playbackFile?.delete()
                                playbackFile = null
                            }
                            mediaStore.delete(item.first)
                            savedAudio = mediaStore.list().filter { it.second == "cough-voice" }
                            if (keptMediaId == item.first) keptMediaId = null
                            message = "Saved recording deleted."
                        }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("DELETE THIS RECORD") }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Text("No audio is sent to a server. Do not record another person without their permission.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
            Button(onClick = onClose, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("CLOSE") }
        }
    }
}
