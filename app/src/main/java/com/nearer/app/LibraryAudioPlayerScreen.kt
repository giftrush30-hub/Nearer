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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
    var isSeeking by remember(uri) { mutableStateOf(false) }
    var connectionError by remember(uri) { mutableStateOf<String?>(null) }
    var connectionAttempt by remember(uri) { mutableStateOf(0) }

    DisposableEffect(uri, connectionAttempt) {
        connectionError = null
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
            }.onFailure {
                connectionError = "NeaRer couldn't start this audio. Check that the file is still available, then try again."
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
                duration = player.duration.takeIf { it > 0 } ?: 0L
                if (!isSeeking) position = player.currentPosition.coerceAtLeast(0)
            }
            kotlinx.coroutines.delay(500)
        }
    }

    Column(
        Modifier.fillMaxSize().background(Midnight).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("‹  BACK TO LIBRARY", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onBack).padding(vertical = 10.dp))
        }

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("YOUR LISTENING SPACE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Surface(color = Panel, shape = RoundedCornerShape(28.dp)) {
                Column(Modifier.fillMaxWidth().padding(vertical = 26.dp, horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("♫", color = Gold, fontSize = 46.sp, fontWeight = FontWeight.Light)
                    Text(title, color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            connectionError != null -> "We couldn't start this audio."
                            controller == null -> "Getting your audio ready…"
                            playing -> "Now playing on this phone"
                            else -> "Ready when you are"
                        },
                        color = if (connectionError != null) Gold else Mint,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (connectionError != null) {
            Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Let's try that again", color = White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(connectionError!!, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    Button(onClick = { controller = null; connectionAttempt++ }, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)) {
                        Text("Try again", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Surface(color = Panel, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("PLAYBACK", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Slider(
                    value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
                    onValueChange = { isSeeking = true; position = it.toLong() },
                    onValueChangeFinished = { controller?.seekTo(position); isSeeking = false },
                    enabled = controller != null && duration > 0,
                    valueRange = 0f..duration.coerceAtLeast(1).toFloat()
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatTime(position), color = White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (duration > 0) formatTime(duration) else "Time unknown", color = Muted, fontSize = 11.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { controller?.seekBack() }, enabled = controller != null,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)
                    ) { Text("↶  15 sec", fontSize = 12.sp) }
                    Button(
                        onClick = { controller?.let { if (it.isPlaying) it.pause() else it.play() } },
                        enabled = controller != null && connectionError == null,
                        modifier = Modifier.weight(1.2f),
                        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)
                    ) { Text(if (playing) "Ⅱ  Pause" else "▶  Play", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    Button(
                        onClick = { controller?.seekForward() }, enabled = controller != null,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)
                    ) { Text("15 sec  ↷", fontSize = 12.sp) }
                }
            }
        }

        Surface(color = Panel, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("SLEEP TIMER", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text("Want to listen as you rest? Choose when NeaRer should stop playing.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf(15, 30, 45, 60).forEach { minutes ->
                        Button(
                            onClick = { timerMinutes = minutes; setSleepTimer(context, minutes) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (timerMinutes == minutes) Mint else Midnight,
                                contentColor = if (timerMinutes == minutes) Midnight else White
                            )
                        ) { Text("${minutes}m", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (timerMinutes == 0) "No timer is set" else "Stops in about $timerMinutes minutes", color = Muted, fontSize = 11.sp)
                    Text(
                        "Cancel",
                        color = Mint,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(enabled = timerMinutes > 0) { timerMinutes = 0; setSleepTimer(context, 0) }.padding(8.dp)
                    )
                }
            }
        }
        Text("Your audio can keep playing while you use other apps. You can control it from your phone's media controls too.", color = Muted, fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(bottom = 12.dp))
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
