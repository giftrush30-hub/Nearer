package com.nearer.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import java.util.concurrent.Executors

@Composable
internal fun LibraryAudioPlayerScreen(uri: Uri, title: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var controller by remember(uri) { mutableStateOf<MediaController?>(null) }
    var playing by remember(uri) { mutableStateOf(false) }
    var position by remember(uri) { mutableStateOf(0L) }
    var duration by remember(uri) { mutableStateOf(0L) }
    var timerMinutes by remember(uri) { mutableStateOf(readRemainingTimerMinutes(context)) }

    DisposableEffect(uri) {
        val token = SessionToken(context, ComponentName(context, LibraryAudioPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        val executor = ContextCompat.getMainExecutor(context)
        future.addListener({
            runCatching {
                val mediaController = future.get()
                controller = mediaController
                val alreadyLoaded = mediaController.currentMediaItem?.localConfiguration?.uri == uri
                if (!alreadyLoaded) {
                    mediaController.setMediaItem(MediaItem.fromUri(uri))
                    mediaController.prepare()
                }
                mediaController.play()
            }
        }, executor)
        onDispose {
            MediaController.releaseFuture(future)
            controller = null
        }
    }
    LaunchedEffect(controller) {
        while (controller != null) {
            val player = controller
            if (player != null) {
                playing = player.isPlaying
                position = player.currentPosition.coerceAtLeast(0)
                duration = player.duration.takeIf { it > 0 } ?: 0L
            }
            kotlinx.coroutines.delay(500)
        }
    }

    Column(Modifier.fillMaxSize().background(Midnight).padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("‹  LIBRARY", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
        Text("AUDIO PLAYER", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(title, color = White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text(if (controller == null) "Connecting to background player…" else "Your audio plays from a separate Android media service.", color = Muted, fontSize = 12.sp)
        Surface(color = Panel, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Slider(value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
                    onValueChange = { position = it.toLong() },
                    onValueChangeFinished = { controller?.seekTo(position) },
                    valueRange = 0f..(duration.coerceAtLeast(1).toFloat()))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatTime(position), color = Muted, fontSize = 10.sp)
                    Text(formatTime(duration), color = Muted, fontSize = 10.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Button(onClick = { controller?.seekBack() }, colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) { Text("−15s") }
                    Button(onClick = {
                        controller?.let { if (it.isPlaying) it.pause() else it.play() }
                    }, enabled = controller != null, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)) {
                        Text(if (playing) "PAUSE" else "PLAY")
                    }
                    Button(onClick = { controller?.seekForward() }, colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) { Text("+15s") }
                }
            }
        }
        Text("SLEEP TIMER", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf(15, 30, 45, 60).forEach { minutes ->
                Button(onClick = { timerMinutes = minutes; setSleepTimer(context, minutes) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (timerMinutes == minutes) Gold else Panel,
                        contentColor = if (timerMinutes == minutes) Midnight else White)) { Text("${minutes}m") }
            }
        }
        Button(onClick = { timerMinutes = 0; setSleepTimer(context, 0) },
            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Muted)) { Text("Cancel sleep timer") }
        Text(if (timerMinutes == 0) "No sleep timer set." else "Playback will stop after $timerMinutes minutes. The timer runs in the background service.", color = Muted, fontSize = 11.sp)
    }
}

private fun readRemainingTimerMinutes(context: Context): Int {
    val deadline = context.getSharedPreferences("nearer_library_audio_resume", Context.MODE_PRIVATE)
        .getLong("sleep_timer_deadline", 0L)
    if (deadline <= System.currentTimeMillis()) return 0
    val remainingMillis = deadline - System.currentTimeMillis()
    return kotlin.math.ceil(remainingMillis / 60_000.0).toInt().coerceIn(1, 240)
}

private fun setSleepTimer(context: Context, minutes: Int) {
    context.startService(Intent(context, LibraryAudioPlaybackService::class.java)
        .setAction(LibraryAudioPlaybackService.ACTION_SET_SLEEP_TIMER)
        .putExtra(LibraryAudioPlaybackService.EXTRA_TIMER_MINUTES, minutes))
}

private fun formatTime(milliseconds: Long): String {
    val seconds = (milliseconds / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
