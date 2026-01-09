package com.airoadtrip.core.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Tour model representing a collection of POIs to visit.
 */
@JsonClass(generateAdapter = true)
data class Tour(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "pois") val pois: List<POI>,
    @Json(name = "createdAt") val createdAt: Long = System.currentTimeMillis(),
    @Json(name = "userInterests") val userInterests: Set<UserInterest> = emptySet(),
    @Json(name = "totalDistance") val totalDistance: Double? = null, // miles
    @Json(name = "estimatedDuration") val estimatedDuration: Int? = null // minutes
) {
    // Computed properties for alternate naming
    val totalDistanceMiles: Double? get() = totalDistance
    val estimatedDurationMinutes: Int? get() = estimatedDuration

    /**
     * Returns the number of POIs in the tour.
     */
    fun poiCount(): Int = pois.size

    /**
     * Returns a formatted distance string.
     */
    fun formattedDistance(): String {
        return totalDistance?.let { "%.1f miles".format(it) } ?: "Unknown distance"
    }

    /**
     * Returns a formatted duration string.
     */
    fun formattedDuration(): String {
        return estimatedDuration?.let {
            val hours = it / 60
            val minutes = it % 60
            when {
                hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
                hours > 0 -> "${hours}h"
                else -> "${minutes}m"
            }
        } ?: "Unknown duration"
    }

    /**
     * Calculates total distance by summing distances between consecutive POIs.
     */
    fun calculateTotalDistance(): Double {
        if (pois.size < 2) return 0.0

        var total = 0.0
        for (i in 0 until pois.size - 1) {
            total += pois[i].location.distanceTo(pois[i + 1].location)
        }
        return total
    }
}

/**
 * Tour history entry for tracking completed tours.
 */
@JsonClass(generateAdapter = true)
data class TourHistory(
    @Json(name = "id") val id: String,
    @Json(name = "tourName") val tourName: String,
    @Json(name = "startedAt") val startedAt: Long,
    @Json(name = "completedAt") val completedAt: Long? = null,
    @Json(name = "duration") val duration: Int? = null, // minutes
    @Json(name = "distance") val distance: Double? = null, // miles
    @Json(name = "poisVisited") val poisVisited: Int = 0
) {
    /**
     * Returns whether the tour was completed.
     */
    fun isCompleted(): Boolean = completedAt != null

    /**
     * Returns formatted completion date.
     */
    fun formattedDate(): String {
        val date = java.util.Date(startedAt)
        return java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.US).format(date)
    }
}
