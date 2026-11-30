package com.nearer.app

import android.os.Handler
import android.os.Looper
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Single shared Library playback session. Media3 owns the foreground notification and
 * system media controls; the service owns the player beyond Activity lifetime.
 */
internal class LibraryAudioPlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val timerHandler = Handler(Looper.getMainLooper())
    private var timerDeadline = 0L
    private val stopForTimer = Runnable {
        session?.player?.let { player ->
            player.pause()
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_URI, player.currentMediaItem?.localConfiguration?.uri?.toString())
                .putLong(KEY_POSITION, player.currentPosition.coerceAtLeast(0L))
                .apply()
        }
        timerDeadline = 0L
    }

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this).build()
        val saved = getSharedPreferences(PREFS, MODE_PRIVATE)
        val savedUri = saved.getString(KEY_URI, null)
        val savedPosition = saved.getLong(KEY_POSITION, 0L).coerceAtLeast(0L)
        if (!savedUri.isNullOrBlank()) {
            player.setMediaItem(androidx.media3.common.MediaItem.fromUri(savedUri))
            player.prepare()
            player.seekTo(savedPosition)
        }
        player.addListener(object : androidx.media3.common.Player.Listener {
            override fun onEvents(player: androidx.media3.common.Player, events: androidx.media3.common.Player.Events) {
                val currentUri = player.currentMediaItem?.localConfiguration?.uri?.toString()
                saved.edit().putString(KEY_URI, currentUri).putLong(KEY_POSITION, player.currentPosition.coerceAtLeast(0L)).apply()
            }
        })
        session = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        timerHandler.removeCallbacks(stopForTimer)
        session?.let {
            it.player.release()
            it.release()
        }
        session = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_SET_SLEEP_TIMER = "com.nearer.app.library.SET_SLEEP_TIMER"
        const val EXTRA_TIMER_MINUTES = "minutes"
        private const val PREFS = "nearer_library_audio_resume"
        private const val KEY_URI = "last_uri"
        private const val KEY_POSITION = "last_position"
    }

    override fun onStartCommand(intent: android.content.Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_SET_SLEEP_TIMER) {
            val minutes = intent.getIntExtra(EXTRA_TIMER_MINUTES, 0).coerceIn(0, 240)
            timerHandler.removeCallbacks(stopForTimer)
            timerDeadline = if (minutes == 0) 0L else System.currentTimeMillis() + minutes * 60_000L
            if (minutes > 0) timerHandler.postDelayed(stopForTimer, minutes * 60_000L)
        }
        return super.onStartCommand(intent, flags, startId)
    }
}
