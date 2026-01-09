package com.airoadtrip.data.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location as AndroidLocation
import android.os.Looper
import androidx.core.content.ContextCompat
import com.airoadtrip.core.models.Location
import com.airoadtrip.domain.service.LocationService
import com.airoadtrip.domain.service.LocationUpdate
import com.google.android.gms.location.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Implementation of LocationService using Google Play Services FusedLocationProviderClient.
 *
 * Provides real-time GPS location tracking for the device.
 */
@Singleton
class LocationServiceImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : LocationService {

    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    private var locationCallback: LocationCallback? = null

    override fun getLocationUpdates(intervalMillis: Long): Flow<LocationUpdate> = callbackFlow {
        if (!hasLocationPermission()) {
            close(SecurityException("Location permission not granted"))
            return@callbackFlow
        }

        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            intervalMillis
        ).apply {
            setMinUpdateIntervalMillis(intervalMillis / 2)
            setWaitForAccurateLocation(false)
        }.build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { location ->
                    trySend(location.toLocationUpdate())
                }
            }
        }

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            close(e)
            return@callbackFlow
        }

        awaitClose {
            locationCallback?.let { fusedLocationClient.removeLocationUpdates(it) }
            locationCallback = null
        }
    }

    override fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    override suspend fun getCurrentLocation(): Location? {
        if (!hasLocationPermission()) {
            return null
        }

        return suspendCancellableCoroutine { continuation ->
            try {
                fusedLocationClient.lastLocation
                    .addOnSuccessListener { androidLocation: AndroidLocation? ->
                        if (androidLocation != null) {
                            continuation.resume(androidLocation.toLocation())
                        } else {
                            // If last location is null, try to get current location
                            val locationRequest = com.google.android.gms.location.CurrentLocationRequest.Builder()
                                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                                .setMaxUpdateAgeMillis(30000) // 30 seconds
                                .build()

                            fusedLocationClient.getCurrentLocation(locationRequest, null)
                                .addOnSuccessListener { freshLocation: AndroidLocation? ->
                                    continuation.resume(freshLocation?.toLocation())
                                }
                                .addOnFailureListener {
                                    continuation.resume(null)
                                }
                        }
                    }
                    .addOnFailureListener {
                        continuation.resume(null)
                    }
            } catch (e: SecurityException) {
                continuation.resume(null)
            }
        }
    }

    override fun stopLocationUpdates() {
        locationCallback?.let { fusedLocationClient.removeLocationUpdates(it) }
        locationCallback = null
    }

    /**
     * Converts Android Location to app's Location model.
     */
    private fun AndroidLocation.toLocation(): Location {
        return Location(
            latitude = latitude,
            longitude = longitude
        )
    }

    /**
     * Converts Android Location to LocationUpdate model.
     */
    private fun AndroidLocation.toLocationUpdate(): LocationUpdate {
        // Convert speed from m/s to mph (1 m/s = 2.23694 mph)
        val speedMph = if (hasSpeed()) speed * 2.23694 else 0.0

        return LocationUpdate(
            location = toLocation(),
            speedMph = speedMph,
            accuracy = if (hasAccuracy()) accuracy.toDouble() else 0.0,
            timestamp = time
        )
    }
}
