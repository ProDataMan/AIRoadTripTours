package com.airoadtrip.data.service

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.utils.Result
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingClient
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Service for managing geofences around POIs for automatic narration triggers.
 *
 * Geofences provide system-level location monitoring that works even when the app
 * is not actively running, enabling seamless narration triggers as users approach POIs.
 */
@Singleton
class GeofencingService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val geofencingClient: GeofencingClient = LocationServices.getGeofencingClient(context)

    /**
     * Sets up geofences for a list of POIs along a tour route.
     *
     * Creates three geofence radii for each POI:
     * - Teaser zone: ~2 miles (triggers approaching narration)
     * - Detailed zone: ~0.5 miles (triggers detailed narration)
     * - Arrival zone: ~500 feet (triggers arrival prompt)
     *
     * @param pois List of POIs to create geofences for
     * @return Result indicating success or failure
     */
    suspend fun setupGeofencesForTour(pois: List<POI>): Result<Unit> {
        if (!hasGeofencingPermission()) {
            return Result.error(GeofencingException.PermissionDenied)
        }

        try {
            val geofences = mutableListOf<Geofence>()

            for (poi in pois) {
                // Teaser zone: ~2 miles (3200 meters) - trigger approaching narration
                geofences.add(
                    buildGeofence(
                        requestId = "${poi.id}_teaser",
                        latitude = poi.location.latitude,
                        longitude = poi.location.longitude,
                        radiusMeters = 3200f,
                        transitionTypes = Geofence.GEOFENCE_TRANSITION_ENTER
                    )
                )

                // Detailed zone: ~0.5 miles (800 meters) - trigger detailed narration
                geofences.add(
                    buildGeofence(
                        requestId = "${poi.id}_detailed",
                        latitude = poi.location.latitude,
                        longitude = poi.location.longitude,
                        radiusMeters = 800f,
                        transitionTypes = Geofence.GEOFENCE_TRANSITION_ENTER
                    )
                )

                // Arrival zone: ~500 feet (150 meters) - trigger arrival prompt
                geofences.add(
                    buildGeofence(
                        requestId = "${poi.id}_arrival",
                        latitude = poi.location.latitude,
                        longitude = poi.location.longitude,
                        radiusMeters = 150f,
                        transitionTypes = Geofence.GEOFENCE_TRANSITION_ENTER
                    )
                )

                // Exit zone: detect when user leaves POI area
                geofences.add(
                    buildGeofence(
                        requestId = "${poi.id}_exit",
                        latitude = poi.location.latitude,
                        longitude = poi.location.longitude,
                        radiusMeters = 300f,
                        transitionTypes = Geofence.GEOFENCE_TRANSITION_EXIT
                    )
                )
            }

            val geofencingRequest = GeofencingRequest.Builder().apply {
                setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
                addGeofences(geofences)
            }.build()

            addGeofences(geofencingRequest)

            Log.d(TAG, "✅ Set up ${geofences.size} geofences for ${pois.size} POIs")
            return Result.Success(Unit)

        } catch (e: Exception) {
            Log.e(TAG, "Failed to setup geofences", e)
            return Result.error(GeofencingException.SetupFailed(e.message ?: "Unknown error"))
        }
    }

    /**
     * Removes all active geofences.
     *
     * @return Result indicating success or failure
     */
    suspend fun removeAllGeofences(): Result<Unit> {
        return suspendCancellableCoroutine { continuation ->
            geofencingClient.removeGeofences(getGeofencePendingIntent())
                .addOnSuccessListener {
                    Log.d(TAG, "✅ Removed all geofences")
                    continuation.resume(Result.Success(Unit))
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "Failed to remove geofences", e)
                    continuation.resume(
                        Result.error(GeofencingException.RemovalFailed(e.message ?: "Unknown error"))
                    )
                }

            continuation.invokeOnCancellation {
                Log.d(TAG, "Geofence removal cancelled")
            }
        }
    }

    /**
     * Removes geofences for specific POI IDs.
     *
     * @param poiIds List of POI IDs to remove geofences for
     * @return Result indicating success or failure
     */
    suspend fun removeGeofencesForPOIs(poiIds: List<String>): Result<Unit> {
        val geofenceIds = poiIds.flatMap { poiId ->
            listOf(
                "${poiId}_teaser",
                "${poiId}_detailed",
                "${poiId}_arrival",
                "${poiId}_exit"
            )
        }

        return suspendCancellableCoroutine { continuation ->
            geofencingClient.removeGeofences(geofenceIds)
                .addOnSuccessListener {
                    Log.d(TAG, "✅ Removed geofences for ${poiIds.size} POIs")
                    continuation.resume(Result.Success(Unit))
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "Failed to remove geofences", e)
                    continuation.resume(
                        Result.error(GeofencingException.RemovalFailed(e.message ?: "Unknown error"))
                    )
                }

            continuation.invokeOnCancellation {
                Log.d(TAG, "Geofence removal cancelled")
            }
        }
    }

    // MARK: - Private Helpers

    /**
     * Checks if app has necessary permissions for geofencing.
     */
    private fun hasGeofencingPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Builds a geofence with the specified parameters.
     */
    private fun buildGeofence(
        requestId: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Float,
        transitionTypes: Int
    ): Geofence {
        return Geofence.Builder()
            .setRequestId(requestId)
            .setCircularRegion(latitude, longitude, radiusMeters)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(transitionTypes)
            .setLoiteringDelay(30000) // 30 seconds dwell time
            .build()
    }

    /**
     * Adds geofences to the system.
     */
    private suspend fun addGeofences(request: GeofencingRequest): Unit =
        suspendCancellableCoroutine { continuation ->
            try {
                geofencingClient.addGeofences(request, getGeofencePendingIntent())
                    .addOnSuccessListener {
                        continuation.resume(Unit)
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "Failed to add geofences", e)
                        throw e
                    }
            } catch (e: SecurityException) {
                Log.e(TAG, "Security exception adding geofences", e)
                throw GeofencingException.PermissionDenied
            }

            continuation.invokeOnCancellation {
                Log.d(TAG, "Add geofences cancelled")
            }
        }

    /**
     * Gets PendingIntent for geofence transitions.
     */
    private fun getGeofencePendingIntent(): PendingIntent {
        val intent = Intent(context, GeofenceBroadcastReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
    }

    companion object {
        private const val TAG = "GeofencingService"
    }
}

/**
 * Errors that can occur during geofencing operations.
 */
sealed class GeofencingException(message: String) : Exception(message) {
    object PermissionDenied : GeofencingException("Location permission not granted for geofencing")
    data class SetupFailed(val reason: String) : GeofencingException("Failed to setup geofences: $reason")
    data class RemovalFailed(val reason: String) : GeofencingException("Failed to remove geofences: $reason")
}
