package com.airoadtrip.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.airoadtrip.MainActivity
import com.airoadtrip.R
import com.airoadtrip.data.service.GeofenceBroadcastReceiver
import com.airoadtrip.core.models.Location
import com.airoadtrip.domain.manager.AudioTourManager
import com.airoadtrip.domain.model.PlaybackState
import com.airoadtrip.domain.service.AudioPlaybackManager
import com.airoadtrip.domain.service.LocationService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service for managing tour audio playback.
 *
 * Allows:
 * - Background audio playback
 * - Media notification controls
 * - Tour state management while app is backgrounded
 */
@AndroidEntryPoint
class TourAudioService : Service() {

    @Inject
    lateinit var audioTourManager: AudioTourManager

    @Inject
    lateinit var audioPlaybackManager: AudioPlaybackManager

    @Inject
    lateinit var locationService: LocationService

    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private var stateMonitoringJob: Job? = null
    private var locationMonitoringJob: Job? = null

    // Exposed state for TourViewModel to observe
    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation: StateFlow<Location?> = _currentLocation.asStateFlow()

    private val _currentSpeed = MutableStateFlow<Double?>(null)
    val currentSpeed: StateFlow<Double?> = _currentSpeed.asStateFlow()

    private val _locationAccuracy = MutableStateFlow<Double>(0.0)
    val locationAccuracy: StateFlow<Double> = _locationAccuracy.asStateFlow()

    private var currentTourName: String? = null
    private var currentPOIName: String? = null
    private var isPlaying = false

    // Geofence broadcast receiver for automatic narration triggers
    private val geofenceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == GeofenceBroadcastReceiver.ACTION_GEOFENCE_NARRATION_TRIGGER) {
                val poiId = intent.getStringExtra(GeofenceBroadcastReceiver.EXTRA_POI_ID)
                val zoneType = intent.getStringExtra(GeofenceBroadcastReceiver.EXTRA_ZONE_TYPE)
                val transitionType = intent.getStringExtra(GeofenceBroadcastReceiver.EXTRA_TRANSITION_TYPE)

                Log.d(TAG, "📍 Geofence trigger: POI=$poiId, Zone=$zoneType, Transition=$transitionType")

                // TODO: Trigger appropriate narration based on zone type
                // This requires extending AudioTourManager interface to support geofence-triggered narrations
                when (zoneType) {
                    "teaser" -> {
                        if (transitionType == "enter") {
                            // Trigger teaser narration (3-5 min away)
                            Log.d(TAG, "🎯 Triggering teaser narration for POI $poiId")
                        }
                    }
                    "detailed" -> {
                        if (transitionType == "enter") {
                            // Trigger detailed narration (1-2 min away)
                            Log.d(TAG, "🎯 Triggering detailed narration for POI $poiId")
                        }
                    }
                    "arrival" -> {
                        if (transitionType == "enter") {
                            // Trigger arrival prompt (< 1 min away)
                            Log.d(TAG, "🎯 Triggering arrival prompt for POI $poiId")
                        } else if (transitionType == "dwell") {
                            // User has been at POI for 30 seconds
                            Log.d(TAG, "🎯 User dwelling at POI $poiId - offer guided tour")
                        }
                    }
                    "exit" -> {
                        if (transitionType == "exit") {
                            // User left POI area, move to next
                            Log.d(TAG, "🎯 User exited POI $poiId")
                        }
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "TourAudioService created")

        // Register geofence broadcast receiver
        val geofenceFilter = IntentFilter(GeofenceBroadcastReceiver.ACTION_GEOFENCE_NARRATION_TRIGGER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.registerReceiver(
                this,
                geofenceReceiver,
                geofenceFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } else {
            registerReceiver(geofenceReceiver, geofenceFilter)
        }
        Log.d(TAG, "✅ Geofence broadcast receiver registered")

        // Create notification channel
        createNotificationChannel()

        // Start as foreground service
        startForeground(NOTIFICATION_ID, buildNotification())

        // Monitor playback state
        monitorPlaybackState()

        // Start location monitoring for proximity tracking
        startLocationMonitoring()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                serviceScope.launch {
                    audioTourManager.pause()
                }
            }
            ACTION_RESUME -> {
                serviceScope.launch {
                    audioTourManager.resume()
                }
            }
            ACTION_SKIP -> {
                serviceScope.launch {
                    audioTourManager.skipNarration()
                }
            }
            ACTION_STOP -> {
                stopTour()
            }
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun monitorPlaybackState() {
        stateMonitoringJob = audioTourManager.playbackState
            .onEach { state ->
                isPlaying = state == PlaybackState.PLAYING
                updateNotification()

                // Stop service when tour completes
                if (state == PlaybackState.COMPLETED || state == PlaybackState.IDLE) {
                    stopSelf()
                }
            }
            .launchIn(serviceScope)

        // Monitor current session for POI name
        serviceScope.launch {
            audioTourManager.sessions.collect { sessions ->
                audioTourManager.currentSessionIndex.collect { currentIndex ->
                    currentPOIName = sessions.getOrNull(currentIndex)?.poiId
                    updateNotification()
                }
            }
        }
    }

    /**
     * Starts location monitoring to track user position and update AudioTourManager.
     * This runs in serviceScope so it survives Activity lifecycle changes.
     */
    private fun startLocationMonitoring() {
        locationMonitoringJob?.cancel()

        locationMonitoringJob = locationService.getLocationUpdates(intervalMillis = 5000L)
            .onEach { update ->
                val currentLoc = update.location
                val currentSpd = update.speedMph

                // Update exposed state for TourViewModel
                _currentLocation.value = currentLoc
                _currentSpeed.value = currentSpd
                _locationAccuracy.value = update.accuracy

                // Update audio tour manager with new location
                audioTourManager.updateLocation(currentLoc)

                Log.d(TAG, "📍 Location update: ${currentLoc.latitude}, ${currentLoc.longitude}, speed=${currentSpd}mph")
            }
            .launchIn(serviceScope)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Tour Audio Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controls for audio tour narration"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(currentTourName ?: "Audio Tour")
            .setContentText(currentPOIName ?: "Tour in progress")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(openAppPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        // Add action buttons
        if (isPlaying) {
            val pauseIntent = createActionIntent(ACTION_PAUSE)
            builder.addAction(
                android.R.drawable.ic_media_pause,
                "Pause",
                pauseIntent
            )
        } else {
            val resumeIntent = createActionIntent(ACTION_RESUME)
            builder.addAction(
                android.R.drawable.ic_media_play,
                "Resume",
                resumeIntent
            )
        }

        val skipIntent = createActionIntent(ACTION_SKIP)
        builder.addAction(
            android.R.drawable.ic_media_next,
            "Skip",
            skipIntent
        )

        val stopIntent = createActionIntent(ACTION_STOP)
        builder.addAction(
            android.R.drawable.ic_delete,
            "Stop Tour",
            stopIntent
        )

        return builder.build()
    }

    private fun updateNotification() {
        val notification = buildNotification()
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun createActionIntent(action: String): PendingIntent {
        val intent = Intent(this, TourAudioService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun stopTour() {
        serviceScope.launch {
            audioTourManager.stopTour()
            stopSelf()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "TourAudioService destroyed")

        // Unregister geofence broadcast receiver
        try {
            unregisterReceiver(geofenceReceiver)
            Log.d(TAG, "✅ Geofence broadcast receiver unregistered")
        } catch (e: IllegalArgumentException) {
            // Receiver was not registered
            Log.w(TAG, "Geofence receiver was not registered")
        }

        // Cancel all monitoring jobs
        stateMonitoringJob?.cancel()
        locationMonitoringJob?.cancel()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "TourAudioService"
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "tour_audio_playback"

        const val ACTION_PAUSE = "com.airoadtrip.action.PAUSE"
        const val ACTION_RESUME = "com.airoadtrip.action.RESUME"
        const val ACTION_SKIP = "com.airoadtrip.action.SKIP"
        const val ACTION_STOP = "com.airoadtrip.action.STOP"

        /**
         * Starts the tour audio service.
         */
        fun start(context: Context, tourName: String?) {
            val intent = Intent(context, TourAudioService::class.java).apply {
                putExtra("tourName", tourName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        /**
         * Stops the tour audio service.
         */
        fun stop(context: Context) {
            val intent = Intent(context, TourAudioService::class.java)
            context.stopService(intent)
        }
    }
}
