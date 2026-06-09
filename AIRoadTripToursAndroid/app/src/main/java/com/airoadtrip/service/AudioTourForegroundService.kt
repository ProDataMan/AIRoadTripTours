package com.airoadtrip.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.airoadtrip.R
import com.airoadtrip.domain.model.PlaybackState
import com.airoadtrip.domain.service.AudioTourService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import javax.inject.Inject

/**
 * Foreground service for audio tour playback.
 * Enables continuous audio playback during background operation (e.g., while driving).
 * Displays persistent notification with playback controls.
 */
@AndroidEntryPoint
class AudioTourForegroundService : Service() {

    @Inject
    lateinit var audioTourService: AudioTourService

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var stateCollectionJob: Job? = null

    private lateinit var notificationManager: NotificationManager

    companion object {
        private const val TAG = "AudioTourForeground"
        private const val CHANNEL_ID = "audio_tour_playback"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START_FOREGROUND = "com.airoadtrip.action.START_FOREGROUND"
        const val ACTION_PLAY = "com.airoadtrip.action.PLAY"
        const val ACTION_PAUSE = "com.airoadtrip.action.PAUSE"
        const val ACTION_STOP = "com.airoadtrip.action.STOP"
        const val ACTION_SKIP_NEXT = "com.airoadtrip.action.SKIP_NEXT"
        const val ACTION_SKIP_PREVIOUS = "com.airoadtrip.action.SKIP_PREVIOUS"

        /**
         * Starts the foreground service.
         */
        fun start(context: Context) {
            val intent = Intent(context, AudioTourForegroundService::class.java).apply {
                action = ACTION_START_FOREGROUND
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }

            Log.d(TAG, "AudioTourForegroundService start requested")
        }

        /**
         * Stops the foreground service.
         */
        fun stop(context: Context) {
            val intent = Intent(context, AudioTourForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
            Log.d(TAG, "AudioTourForegroundService stop requested")
        }

        /**
         * Sends a play action to the service.
         */
        fun play(context: Context) {
            val intent = Intent(context, AudioTourForegroundService::class.java).apply {
                action = ACTION_PLAY
            }
            context.startService(intent)
        }

        /**
         * Sends a pause action to the service.
         */
        fun pause(context: Context) {
            val intent = Intent(context, AudioTourForegroundService::class.java).apply {
                action = ACTION_PAUSE
            }
            context.startService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "AudioTourForegroundService created")

        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()

        // Observe tour state and update notification
        stateCollectionJob = serviceScope.launch {
            audioTourService.tourState.collectLatest { state ->
                val notification = createNotification(state.playbackState, state.getCurrentSession()?.poiName)
                notificationManager.notify(NOTIFICATION_ID, notification)

                // Stop service when tour completes or errors
                if (state.playbackState == PlaybackState.COMPLETED ||
                    state.playbackState == PlaybackState.ERROR ||
                    state.playbackState == PlaybackState.IDLE) {
                    stopSelf()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "AudioTourForegroundService started with action: ${intent?.action}")

        when (intent?.action) {
            ACTION_PLAY -> {
                serviceScope.launch {
                    audioTourService.play()
                }
            }
            ACTION_PAUSE -> {
                serviceScope.launch {
                    audioTourService.pause()
                }
            }
            ACTION_STOP -> {
                serviceScope.launch {
                    audioTourService.stop()
                }
                stopSelf()
            }
            ACTION_SKIP_NEXT -> {
                serviceScope.launch {
                    audioTourService.skipToNext()
                }
            }
            ACTION_SKIP_PREVIOUS -> {
                serviceScope.launch {
                    audioTourService.skipToPrevious()
                }
            }
            ACTION_START_FOREGROUND -> {
                val notification = createNotification(PlaybackState.READY, "Audio Tour")
                startForeground(NOTIFICATION_ID, notification)
            }
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        Log.d(TAG, "AudioTourForegroundService destroyed")
        stateCollectionJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Audio Tour Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controls for audio tour playback"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

            notificationManager.createNotificationChannel(channel)
            Log.d(TAG, "Notification channel created")
        }
    }

    private fun createNotification(playbackState: PlaybackState, poiName: String?): Notification {
        val contentIntent = packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
            PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Audio Tour")
            .setContentText(poiName ?: "Ready to play")
            .setSmallIcon(android.R.drawable.ic_media_play) // Using standard Android icon
            .setContentIntent(contentIntent)
            .setOngoing(playbackState == PlaybackState.PLAYING)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        // Add playback controls
        when (playbackState) {
            PlaybackState.PLAYING -> {
                builder.addAction(createAction(ACTION_SKIP_PREVIOUS, "Previous", android.R.drawable.ic_media_previous))
                builder.addAction(createAction(ACTION_PAUSE, "Pause", android.R.drawable.ic_media_pause))
                builder.addAction(createAction(ACTION_SKIP_NEXT, "Next", android.R.drawable.ic_media_next))
                builder.addAction(createAction(ACTION_STOP, "Stop", android.R.drawable.ic_delete))
            }
            PlaybackState.PAUSED -> {
                builder.addAction(createAction(ACTION_SKIP_PREVIOUS, "Previous", android.R.drawable.ic_media_previous))
                builder.addAction(createAction(ACTION_PLAY, "Play", android.R.drawable.ic_media_play))
                builder.addAction(createAction(ACTION_SKIP_NEXT, "Next", android.R.drawable.ic_media_next))
                builder.addAction(createAction(ACTION_STOP, "Stop", android.R.drawable.ic_delete))
            }
            PlaybackState.READY -> {
                builder.addAction(createAction(ACTION_PLAY, "Play", android.R.drawable.ic_media_play))
                builder.addAction(createAction(ACTION_STOP, "Stop", android.R.drawable.ic_delete))
            }
            else -> {
                // No actions for other states
            }
        }

        // Use MediaStyle for better media controls appearance
        val mediaStyle = androidx.media.app.NotificationCompat.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2) // Show up to 3 actions in compact view

        builder.setStyle(mediaStyle)

        return builder.build()
    }

    private fun createAction(action: String, title: String, iconResId: Int): NotificationCompat.Action {
        val intent = Intent(this, AudioTourForegroundService::class.java).apply {
            this.action = action
        }

        val pendingIntent = PendingIntent.getService(
            this,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Action.Builder(iconResId, title, pendingIntent).build()
    }
}
