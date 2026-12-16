package com.motoveyn.app.media

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import com.motoveyn.app.model.MediaState
import com.motoveyn.app.service.MotoveynNotificationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Real Android MediaSessionManager bridge.
 * Reads actual active media sessions (Spotify, YouTube Music, etc.) and dispatches
 * real play/pause/next/previous TransportControls. Reports inactive when nothing is playing.
 */
class RealMediaController(private val context: Context) {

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
        }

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
        val ctrl = activeController ?: run {
            refresh()
            activeController
        } ?: return
        val isPlaying = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
        if (isPlaying) ctrl.transportControls.pause() else ctrl.transportControls.play()
        refresh()
    }

    fun skipNext() {
        activeController?.transportControls?.skipToNext()
        refresh()
    }

    fun skipPrevious() {
        activeController?.transportControls?.skipToPrevious()
        refresh()
    }
}
