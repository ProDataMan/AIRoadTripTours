package com.airoadtrip.data.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.airoadtrip.core.models.Location
import com.airoadtrip.domain.service.LocationService
import com.airoadtrip.domain.service.LocationUpdate
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service for background location tracking during active tours.
 *
 * This service runs as a foreground service to enable continuous location updates
 * even when the app is in the background, allowing real-time POI narration and
 * navigation updates during tours.
 */
@AndroidEntryPoint
class TourLocationTrackingService : Service() {

    @Inject
    lateinit var locationService: LocationService

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _locationUpdates = MutableSharedFlow<LocationUpdate>(replay = 1)
    val locationUpdates: SharedFlow<LocationUpdate> = _locationUpdates.asSharedFlow()

    private var isTracking = false

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Tour location tracking service created")
    }

    override fun onBind(intent: Intent?): IBinder {
        return binder
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_TRACKING -> startTracking()
            ACTION_STOP_TRACKING -> stopTracking()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        stopTracking()
        serviceScope.cancel()
        Log.d(TAG, "Tour location tracking service destroyed")
    }

    /**
     * Starts tracking location in the foreground.
     */
    private fun startTracking() {
        if (isTracking) {
            Log.d(TAG, "Already tracking location")
            return
        }

        if (!locationService.hasLocationPermission()) {
            Log.w(TAG, "Location permission not granted")
            stopSelf()
            return
        }

        // Create notification channel for Android O+
        createNotificationChannel()

        // Start as foreground service
        val notification = createNotification()
        startForeground(NOTIFICATION_ID, notification)

        // Start collecting location updates
        serviceScope.launch {
            locationService.getLocationUpdates(LOCATION_UPDATE_INTERVAL_MS)
                .catch { e ->
                    Log.e(TAG, "Location updates error", e)
                    stopSelf()
                }
                .collect { update ->
                    _locationUpdates.emit(update)
                    updateNotification(update.location)
                }
        }

        isTracking = true
        Log.d(TAG, "Started tour location tracking")
    }

    /**
     * Stops tracking location and removes foreground service.
     */
    private fun stopTracking() {
        if (!isTracking) {
            return
        }

        locationService.stopLocationUpdates()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()

        isTracking = false
        Log.d(TAG, "Stopped tour location tracking")
    }

    /**
     * Creates notification channel for Android O+.
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Tour Location Tracking",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Tracks your location during active tours for real-time narration"
                setShowBadge(false)
            }

            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Creates foreground service notification.
     */
    private fun createNotification(): Notification {
        // Create intent to open app when notification is tapped
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("AI Road Trip Tours")
            .setContentText("Tracking your location for tour narration")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    /**
     * Updates notification with current location info.
     */
    private fun updateNotification(location: Location) {
        val notification = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("AI Road Trip Tours")
            .setContentText("Active tour • ${String.format("%.4f, %.4f", location.latitude, location.longitude)}")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    /**
     * Binder for local service binding.
     */
    inner class LocalBinder : Binder() {
        fun getService(): TourLocationTrackingService = this@TourLocationTrackingService
    }

    companion object {
        private const val TAG = "TourLocationTracking"
        private const val NOTIFICATION_ID = 1001
        private const val NOTIFICATION_CHANNEL_ID = "tour_location_tracking"
        private const val LOCATION_UPDATE_INTERVAL_MS = 5000L // 5 seconds

        const val ACTION_START_TRACKING = "com.airoadtrip.action.START_TRACKING"
        const val ACTION_STOP_TRACKING = "com.airoadtrip.action.STOP_TRACKING"

        /**
         * Starts the location tracking service.
         */
        fun startService(context: Context) {
            val intent = Intent(context, TourLocationTrackingService::class.java).apply {
                action = ACTION_START_TRACKING
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        /**
         * Stops the location tracking service.
         */
        fun stopService(context: Context) {
            val intent = Intent(context, TourLocationTrackingService::class.java).apply {
                action = ACTION_STOP_TRACKING
            }
            context.startService(intent)
        }
    }
}
