package com.nearer.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

@Composable
internal fun LibraryAudioPlayerScreen(uri: Uri, title: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var controller by remember(uri) { mutableStateOf<MediaController?>(null) }
    var playing by remember(uri) { mutableStateOf(false) }
    var position by remember(uri) { mutableStateOf(0L) }
    var duration by remember(uri) { mutableStateOf(0L) }
    var timerMinutes by remember(uri) { mutableStateOf(readRemainingTimerMinutes(context)) }
    var isSeeking by remember(uri) { mutableStateOf(false) }
    var connectionError by remember(uri) { mutableStateOf(false) }
    var connectionAttempt by remember(uri) { mutableStateOf(0) }

    DisposableEffect(uri, connectionAttempt) {
        connectionError = false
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
                connectionError = true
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
        Modifier.fillMaxSize().background(Midnight).verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Text("‹  BACK TO LIBRARY", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
        Text("NOW PLAYING", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)

        Box(
            Modifier.fillMaxWidth().height(220.dp).background(
                Brush.linearGradient(listOf(Color(0xFF263B59), Color(0xFF101A2B), Color(0xFF765A25))),
                RoundedCornerShape(24.dp)
            ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("♫", color = Gold, fontSize = 66.sp, fontWeight = FontWeight.Light)
                Text("NEARER LISTENING ROOM", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("A quiet place to listen and learn", color = Color(0xFFD8D2C4), fontSize = 11.sp)
            }
        }

        Text(title, color = White, fontSize = 21.sp, fontWeight = FontWeight.Bold,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth())
        Text(
            when {
                connectionError -> "NeaRer could not start this audio. Check that the file is still available."
                controller == null -> "Connecting to your audio…"
                else -> "Playing from a file on this phone. You can leave this screen and keep listening."
            },
            color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        if (connectionError) {
            Button(onClick = { connectionAttempt++ }, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)) {
                Text("TRY AGAIN", fontWeight = FontWeight.Bold)
            }
        }

        Surface(color = Panel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Slider(
                    value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
                    onValueChange = { position = it.toLong(); isSeeking = true },
                    onValueChangeFinished = { controller?.seekTo(position); isSeeking = false },
                    valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
                    enabled = controller != null && duration > 0
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatTime(position), color = Gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(formatTime(duration), color = Muted, fontSize = 11.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { controller?.seekBack() }, enabled = controller != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) { Text("−15 sec") }
                    Button(
                        onClick = { controller?.let { if (it.isPlaying) it.pause() else it.play() } },
                        enabled = controller != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight),
                        shape = RoundedCornerShape(18.dp)
                    ) { Text(if (playing) "Ⅱ  PAUSE" else "▶  PLAY", fontWeight = FontWeight.ExtraBold) }
                    Button(onClick = { controller?.seekForward() }, enabled = controller != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) { Text("+15 sec") }
                }
            }
        }

        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("SLEEP TIMER", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Let NeaRer stop playback when it is time to rest.", color = Muted, fontSize = 11.sp)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf(15, 30, 45, 60).forEach { minutes ->
                        Button(onClick = { timerMinutes = minutes; setSleepTimer(context, minutes) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (timerMinutes == minutes) Gold else Midnight,
                                contentColor = if (timerMinutes == minutes) Midnight else White
                            )) { Text("${minutes} min") }
                    }
                }
                Button(onClick = { timerMinutes = 0; setSleepTimer(context, 0) },
                    colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Muted)) {
                    Text("Turn timer off")
                }
                Text(
                    if (timerMinutes == 0) "No sleep timer is set."
                    else "Playback will stop after $timerMinutes minutes. The timer keeps working in the background.",
                    color = Muted, fontSize = 10.sp
                )
            }
        }
        Spacer(Modifier.height(8.dp))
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
