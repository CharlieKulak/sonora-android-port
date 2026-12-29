package org.sonorahq.sonora.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LocalPlaybackSnapshot(
    val active: Boolean = false,
    val queue: List<LocalAudioTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
) {
    val currentTrack: LocalAudioTrack?
        get() = queue.getOrNull(currentIndex)
}

/**
 * Plays local device / SD card audio files using Media3 ExoPlayer.
 * Audio focus is managed centrally by [org.sonorahq.sonora.service.MediaPlaybackService]
 * (`handleAudioFocus = false`) so ExoPlayer and the foreground service never compete for focus.
 */
class LocalAudioEngine(
    context: Context,
    private val onError: (String) -> Unit = {},
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(context.applicationContext)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            /* handleAudioFocus = */ false,
        )
        .setHandleAudioBecomingNoisy(false)
        .build()

    private val _state = MutableStateFlow(LocalPlaybackSnapshot())
    val state: StateFlow<LocalPlaybackSnapshot> = _state.asStateFlow()

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = syncState()
            override fun onPlaybackStateChanged(playbackState: Int) = syncState()
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = syncState()
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = syncState()
            override fun onRepeatModeChanged(repeatMode: Int) = syncState()
            override fun onPlayerError(error: PlaybackException) {
                Log.e("LocalAudioEngine", "Playback error: ${error.errorCodeName}", error)
                onError("Local playback error: ${error.localizedMessage ?: error.errorCodeName}")
                syncState()
            }
        })

        scope.launch {
            while (isActive) {
                if (_state.value.active && exoPlayer.isPlaying) {
                    _state.update {
                        it.copy(
                            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                            durationMs = exoPlayer.duration.takeIf { d -> d > 0L }
                                ?: it.currentTrack?.durationMs ?: 0L,
                        )
                    }
                }
                delay(400)
            }
        }
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else mainHandler.post(block)
    }

    private fun syncState() {
        _state.update { cur ->
            if (!cur.active) return@update cur
            val idx = exoPlayer.currentMediaItemIndex.takeIf { it in cur.queue.indices }
                ?: cur.currentIndex
            cur.copy(
                currentIndex = idx,
                isPlaying = exoPlayer.isPlaying,
                isLoading = exoPlayer.playbackState == Player.STATE_BUFFERING,
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                durationMs = exoPlayer.duration.takeIf { d -> d > 0L }
                    ?: cur.queue.getOrNull(idx)?.durationMs ?: 0L,
                shuffle = exoPlayer.shuffleModeEnabled,
                repeatMode = exoPlayer.repeatMode,
            )
        }
    }

    fun playTracks(tracks: List<LocalAudioTrack>, startIndex: Int) = onMain {
        if (tracks.isEmpty()) return@onMain
        val safeIndex = startIndex.coerceIn(tracks.indices)
        exoPlayer.setMediaItems(
            tracks.map { MediaItem.fromUri(it.contentUri) },
            safeIndex,
            0L,
        )
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        exoPlayer.play()
        _state.value = LocalPlaybackSnapshot(
            active = true,
            queue = tracks,
            currentIndex = safeIndex,
            isPlaying = true,
            isLoading = true,
            positionMs = 0L,
            durationMs = tracks[safeIndex].durationMs,
            shuffle = exoPlayer.shuffleModeEnabled,
            repeatMode = exoPlayer.repeatMode,
        )
    }

    fun queueNext(track: LocalAudioTrack) = onMain {
        val cur = _state.value
        if (!cur.active || cur.queue.isEmpty()) {
            playTracks(listOf(track), 0)
            return@onMain
        }
        val insertAt = (exoPlayer.currentMediaItemIndex + 1).coerceIn(0, cur.queue.size)
        val updated = cur.queue.toMutableList().apply { add(insertAt, track) }
        exoPlayer.addMediaItem(insertAt, MediaItem.fromUri(track.contentUri))
        _state.update { it.copy(queue = updated) }
    }

    fun queueEnd(track: LocalAudioTrack) = onMain {
        val cur = _state.value
        if (!cur.active || cur.queue.isEmpty()) {
            playTracks(listOf(track), 0)
            return@onMain
        }
        val updated = cur.queue + track
        exoPlayer.addMediaItem(MediaItem.fromUri(track.contentUri))
        _state.update { it.copy(queue = updated) }
    }

    fun deactivate() = onMain {
        if (_state.value.active) {
            exoPlayer.pause()
            _state.update { it.copy(active = false, isPlaying = false) }
        }
    }

    fun togglePlayPause() = onMain {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            exoPlayer.play()
        }
        syncState()
    }

    fun pause() = onMain {
        exoPlayer.pause()
        syncState()
    }

    fun resume() = onMain {
        if (exoPlayer.playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(0L)
        }
        exoPlayer.play()
        syncState()
    }

    fun setVolume(volume: Float) = onMain {
        exoPlayer.volume = volume.coerceIn(0f, 1f)
    }

    fun next() = onMain {
        if (exoPlayer.hasNextMediaItem()) {
            exoPlayer.seekToNextMediaItem()
            exoPlayer.play()
        }
        syncState()
    }

    fun previous() = onMain {
        if (exoPlayer.currentPosition > 3000L) {
            exoPlayer.seekTo(0L)
        } else if (exoPlayer.hasPreviousMediaItem()) {
            exoPlayer.seekToPreviousMediaItem()
            exoPlayer.play()
        } else {
            exoPlayer.seekTo(0L)
        }
        syncState()
    }

    fun seekTo(positionMs: Long) = onMain {
        exoPlayer.seekTo(positionMs.coerceAtLeast(0L))
        syncState()
    }

    fun jumpTo(index: Int) = onMain {
        if (index in _state.value.queue.indices) {
            exoPlayer.seekTo(index, 0L)
            exoPlayer.play()
            syncState()
        }
    }

    fun removeFromQueue(index: Int) = onMain {
        val cur = _state.value
        if (index !in cur.queue.indices || index == cur.currentIndex) return@onMain
        val updated = cur.queue.toMutableList().apply { removeAt(index) }
        exoPlayer.removeMediaItem(index)
        val newCurIdx = if (index < cur.currentIndex) cur.currentIndex - 1 else cur.currentIndex
        _state.update { it.copy(queue = updated, currentIndex = newCurIdx) }
    }

    fun setShuffle(enabled: Boolean) = onMain {
        exoPlayer.shuffleModeEnabled = enabled
        syncState()
    }

    fun cycleRepeat() = onMain {
        exoPlayer.repeatMode = when (exoPlayer.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        syncState()
    }

    fun release() = onMain {
        exoPlayer.release()
    }
}
