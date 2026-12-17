package com.motoveyn.app.media

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.view.KeyEvent
import com.motoveyn.app.model.MediaState
import com.motoveyn.app.service.MotoveynNotificationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Real Android MediaSessionManager + AudioManager MediaKey bridge.
 * Reads actual active media sessions (Spotify, YouTube Music, etc.) and dispatches
 * real play/pause/next/previous TransportControls with KeyEvent fallback.
 */
class RealMediaController(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _mediaState = MutableStateFlow(MediaState(hasActiveSession = false))
    val mediaState: StateFlow<MediaState> = _mediaState.asStateFlow()

    private var activeController: MediaController? = null

    fun refresh() {
        val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        val listenerComponent = ComponentName(context, MotoveynNotificationListener::class.java)
        val controllers = try {
            msm.getActiveSessions(listenerComponent)
        } catch (_: SecurityException) {
            _mediaState.value = MediaState(hasActiveSession = false)
            activeController = null
            return
        } catch (_: Exception) {
            emptyList()
        }

        val chosen = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull {
            it.metadata != null
        } ?: controllers.firstOrNull()

        activeController = chosen
        if (chosen == null) {
            _mediaState.value = MediaState(hasActiveSession = false)
            return
        }

        val meta = chosen.metadata
        val pb = chosen.playbackState
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
        val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val pos = pb?.position ?: 0L
        val progress = if (duration > 0L) (pos.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING

        if (title == null) {
            _mediaState.value = MediaState(hasActiveSession = false)
        } else {
            val pkgLabel = chosen.packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
            _mediaState.value = MediaState(
                hasActiveSession = true,
                title = title,
                artist = artist,
                sourceApp = pkgLabel,
                isPlaying = isPlaying,
                progress = progress
            )
        }
    }

    fun togglePlayPause() {
        refresh()
        val ctrl = activeController
        if (ctrl != null) {
            val isPlaying = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
            if (isPlaying) ctrl.transportControls.pause() else ctrl.transportControls.play()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
        refresh()
    }

    fun skipNext() {
        refresh()
        val ctrl = activeController
        if (ctrl != null) {
            ctrl.transportControls.skipToNext()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
        refresh()
    }

    fun skipPrevious() {
        refresh()
        val ctrl = activeController
        if (ctrl != null) {
            ctrl.transportControls.skipToPrevious()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
        refresh()
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val mgr = audioManager ?: return
        val now = SystemClock.uptimeMillis()
        runCatching {
            mgr.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            mgr.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }
}
