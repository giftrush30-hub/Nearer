package com.nearer.app

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

@Composable
internal fun ScannerSoundScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val main = remember { Handler(Looper.getMainLooper()) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    var allowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Listen to a sound, then take a short reading. No sound is uploaded.") }
    var reading by remember { mutableStateOf<ScannerSoundReading?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
        if (!it) status = "Microphone access was not allowed. You can still leave this screen."
    }
    DisposableEffect(Unit) { onDispose { executor.shutdownNow() } }
    Column(
        modifier = Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("SOUND SCANNER", color = NeaRerPalette.Gold, fontSize = 11.sp)
        Text("Explore the sound around you", color = NeaRerPalette.TextPrimary, fontSize = 24.sp)
        Text("Hold your phone near the sound. Keep the microphone uncovered. We listen for up to five seconds and show a sound-level reading and a rough pitch estimate.", color = NeaRerPalette.TextMuted, fontSize = 13.sp, lineHeight = 20.sp)
        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(status, color = NeaRerPalette.TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                reading?.let { value ->
                    Text("SOUND LEVEL  ${"%.1f".format(value.levelDbfs)} dBFS", color = NeaRerPalette.Gold, fontSize = 17.sp)
                    Text("PEAK  ${"%.0f".format(value.peak * 100)}%", color = NeaRerPalette.TextPrimary, fontSize = 14.sp)
                    Text(value.estimatedFrequencyHz?.let { "ROUGH PITCH  ${it.toInt()} Hz" } ?: "PITCH  Not clear enough to estimate", color = NeaRerPalette.TextPrimary, fontSize = 14.sp)
                    Text("These are phone-microphone estimates, not a certified sound meter or a diagnosis of a machine.", color = NeaRerPalette.TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
                }
            }
        }
        Button(
            onClick = {
                if (!allowed) permission.launch(Manifest.permission.RECORD_AUDIO)
                else if (!busy) {
                    busy = true
                    reading = null
                    status = "Listening now…"
                    executor.execute {
                        var recorder: AudioRecord? = null
                        try {
                            val rate = 16000
                            val minimum = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                            check(minimum > 0) { "This phone cannot start microphone recording." }
                            recorder = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minimum * 2, 8192))
                            check(recorder.state == AudioRecord.STATE_INITIALIZED) { "The microphone is not ready." }
                            val samples = ShortArray(rate * 5)
                            recorder.startRecording()
                            var offset = 0
                            while (offset < samples.size && !Thread.currentThread().isInterrupted) {
                                val count = recorder.read(samples, offset, samples.size - offset)
                                if (count < 0) throw IllegalStateException("The microphone stopped unexpectedly.")
                                if (count > 0) offset += count
                            }
                            check(offset > rate / 2) { "There was not enough sound to measure. Try again." }
                            val result = ScannerSoundAnalyzer.analyze(samples.copyOf(offset), rate)
                            main.post {
                                reading = result
                                status = "Reading complete. Your sound stayed on this phone."
                                ScannerHistoryStore.record(
                                    context,
                                    "sound",
                                    "Sound reading",
                                    "${"%.1f".format(result.levelDbfs)} dBFS · ${result.estimatedFrequencyHz?.toInt()?.let { "$it Hz" } ?: "pitch unclear"}",
                                    measurementValue = result.levelDbfs.toDouble(),
                                    measurementUnit = "dBFS",
                                    quality = if (result.estimatedFrequencyHz == null) "Pitch unclear" else "Rough pitch estimate",
                                    limitation = "Uncalibrated phone microphone estimate; not a certified sound-pressure reading"
                                )
                                busy = false
                            }
                        } catch (error: Exception) {
                            main.post { status = error.message ?: "We could not read that sound. Please try again."; busy = false }
                        } finally {
                            try { recorder?.stop() } catch (_: Exception) { }
                            recorder?.release()
                        }
                    }
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
        ) { Text(if (busy) "LISTENING…" else "TAKE A 5-SECOND READING") }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("BACK TO SCANNERS") }
    }
}
