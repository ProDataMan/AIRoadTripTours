package com.airoadtrip.domain.service

import com.airoadtrip.core.models.Location
import kotlinx.coroutines.flow.Flow

/**
 * Service for managing location updates and permissions.
 *
 * This is an interface to be implemented by the data layer.
 */
interface LocationService {
    /**
     * Starts location updates with the specified interval.
     *
     * @param intervalMillis Update interval in milliseconds
     * @return Flow of location updates
     */
    fun getLocationUpdates(intervalMillis: Long): Flow<LocationUpdate>

    /**
     * Checks if location permissions are granted.
     *
     * @return true if permissions are granted, false otherwise
     */
    fun hasLocationPermission(): Boolean

    /**
     * Gets the current location once without continuous updates.
     *
     * @return Current location or null if unavailable
     */
    suspend fun getCurrentLocation(): Location?

    /**
     * Stops location updates.
     */
    fun stopLocationUpdates()
}

/**
 * Represents a location update from the device.
 */
data class LocationUpdate(
    val location: Location,
    val speedMph: Double? = null,
    val accuracy: Double,
    val timestamp: Long
)
