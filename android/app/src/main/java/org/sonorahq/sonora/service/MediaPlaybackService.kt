package org.sonorahq.sonora.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media.session.MediaButtonReceiver
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.sonorahq.sonora.MainActivity
import org.sonorahq.sonora.R
import org.sonorahq.sonora.SonoraApp
import org.sonorahq.sonora.model.ActiveNowPlaying
import org.sonorahq.sonora.model.SonoraController

/**
 * Foreground MediaSession service that keeps Sonora playing reliably in the background
 * (e.g., while gaming on the Retroid Pocket Duo's top screen or with the screen off),
 * exposes lockscreen & notification controls, and centrally owns Android audio focus.
 */
class MediaPlaybackService : Service() {
    companion object {
        private const val CHANNEL_ID = "sonora_playback"
        private const val NOTIF_ID = 1001
        private const val ACTION_PREV = "org.sonorahq.sonora.ACTION_PREV"
        private const val ACTION_TOGGLE = "org.sonorahq.sonora.ACTION_TOGGLE"
        private const val ACTION_NEXT = "org.sonorahq.sonora.ACTION_NEXT"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var controller: SonoraController
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var audioManager: AudioManager
    private lateinit var imageLoader: ImageLoader
    private var focusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var resumeOnFocusGain = false
    private var lastArtModel: Any? = null
    private var cachedArtwork: Bitmap? = null
    private var inForeground = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                controller.standAside()
            }
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                resumeOnFocusGain = false
                controller.standAside()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                if (controller.nowPlaying.value.isPlaying) {
                    resumeOnFocusGain = true
                    controller.standAside()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                controller.localEngine.setVolume(0.25f)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                controller.localEngine.setVolume(1.0f)
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    controller.resume()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        controller = (application as SonoraApp).controller
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        imageLoader = ImageLoader(this)
        createChannel()

        val sonora = controller
        mediaSession = MediaSessionCompat(this, "SonoraMediaSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = sonora.resume()
                override fun onPause() = sonora.pause()
                override fun onSkipToNext() = sonora.next()
                override fun onSkipToPrevious() = sonora.previous()
                override fun onSeekTo(pos: Long) = sonora.seekTo(pos)
                override fun onStop() = sonora.pause()
            })
            isActive = true
        }

        registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))

        scope.launch {
            controller.nowPlaying.collect { state ->
                if (state.isPlaying && !hasAudioFocus) {
                    requestAudioFocus()
                }
                updateMediaSession(state)
                if (state.hasTrack) {
                    postNotification(state)
                    if (state.coverModel != lastArtModel) {
                        lastArtModel = state.coverModel
                        loadArtworkAsync(state)
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        MediaButtonReceiver.handleIntent(mediaSession, intent)
        when (intent?.action) {
            ACTION_PREV -> controller.previous()
            ACTION_TOGGLE -> controller.togglePlayPause()
            ACTION_NEXT -> controller.next()
        }
        val state = controller.nowPlaying.value
        if (state.hasTrack) {
            postNotification(state)
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        runCatching { unregisterReceiver(noisyReceiver) }
        abandonAudioFocus()
        mediaSession.isActive = false
        mediaSession.release()
        scope.cancel()
        super.onDestroy()
    }

    private fun requestAudioFocus() {
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener(focusListener)
                .build()
                .also { focusRequest = it }
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            )
        }
        hasAudioFocus = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
    }

    private fun abandonAudioFocus() {
        hasAudioFocus = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusListener)
        }
    }

    private fun updateMediaSession(state: ActiveNowPlaying) {
        val pbState = when {
            state.isLoading -> PlaybackStateCompat.STATE_BUFFERING
            state.isPlaying -> PlaybackStateCompat.STATE_PLAYING
            state.hasTrack -> PlaybackStateCompat.STATE_PAUSED
            else -> PlaybackStateCompat.STATE_NONE
        }
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_SEEK_TO

        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(pbState, state.positionMs, if (state.isPlaying) 1f else 0f)
                .build()
        )

        if (state.hasTrack) {
            val meta = MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, state.title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, state.artist)
                .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, state.album)
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, state.durationMs)
            cachedArtwork?.let {
                meta.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it)
            }
            mediaSession.setMetadata(meta.build())
        }
    }

    private fun loadArtworkAsync(state: ActiveNowPlaying) {
        val model = state.coverModel ?: run {
            cachedArtwork = null
            return
        }
        scope.launch(Dispatchers.IO) {
            val req = ImageRequest.Builder(this@MediaPlaybackService)
                .data(model)
                .allowHardware(false)
                .size(256)
                .build()
            val bmp = (runCatching { imageLoader.execute(req) }.getOrNull() as? SuccessResult)
                ?.drawable
                ?.let { (it as? BitmapDrawable)?.bitmap }
            cachedArtwork = bmp
            val cur = controller.nowPlaying.value
            if (cur.hasTrack) {
                updateMediaSession(cur)
                postNotification(cur)
            }
        }
    }

    private fun postNotification(state: ActiveNowPlaying) {
        val notification = buildNotification(state)
        if (state.isPlaying) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(NOTIF_ID, notification)
            }
            inForeground = true
        } else {
            if (inForeground) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    stopForeground(STOP_FOREGROUND_DETACH)
                } else {
                    @Suppress("DEPRECATION")
                    stopForeground(false)
                }
                inForeground = false
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(state: ActiveNowPlaying): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        fun actionPending(action: String, code: Int): PendingIntent =
            PendingIntent.getService(
                this,
                code,
                Intent(this, MediaPlaybackService::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        val playPauseIcon = if (state.isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val playPauseTitle = if (state.isPlaying) "Pause" else "Play"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sonora_notif)
            .setContentTitle(state.title)
            .setContentText(state.artist.ifBlank { state.album })
            .setLargeIcon(cachedArtwork)
            .setContentIntent(contentIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(state.isPlaying)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Previous", actionPending(ACTION_PREV, 1))
            .addAction(playPauseIcon, playPauseTitle, actionPending(ACTION_TOGGLE, 2))
            .addAction(android.R.drawable.ic_media_next, "Next", actionPending(ACTION_NEXT, 3))
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Sonora Playback",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Active music playback controls"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }
}
