package com.airoadtrip.domain.model

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI

/**
 * Represents an active tour in progress.
 */
data class ActiveTour(
    val tourId: String,
    val tourName: String,
    val pois: List<POI>,
    val currentPOI: POI?,
    val currentPOIIndex: Int,
    val startLocation: Location?,
    val estimatedTimeToNextPOI: Double? = null,  // in minutes
    val distanceToNextPOI: Double? = null         // in miles
) {
    /**
     * Currently active POI (alias for currentPOI).
     */
    val poi: POI? get() = currentPOI

    /**
     * Formatted distance string.
     */
    val formattedDistance: String
        get() = distanceToNextPOI?.let { "%.1f mi".format(it) } ?: "-- mi"

    /**
     * Formatted ETA string.
     */
    val formattedETA: String
        get() = estimatedTimeToNextPOI?.let {
            val minutes = it.toInt()
            "$minutes min"
        } ?: "-- min"
}
