package com.music.saturn.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.music.saturn.MainActivity
import com.music.saturn.SaturnApplication
import com.music.saturn.backend.BitChordMedia3Engine

/**
 * Foreground MediaSessionService exposing BitChord's playback engine to notifications,
 * lock screen, and Bluetooth controls.
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val engine = (application as? SaturnApplication)?.container?.playbackEngine as? BitChordMedia3Engine
            ?: return
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        mediaSession = MediaSession.Builder(this, engine.sessionPlayer)
            .setSessionActivity(sessionActivity)
            .build()
        engine.onSessionPlayerChanged = { newPlayer ->
            mediaSession?.setPlayer(newPlayer)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        (application as? SaturnApplication)?.container?.playbackEngine
            ?.let { it as? BitChordMedia3Engine }
            ?.onSessionPlayerChanged = null
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
