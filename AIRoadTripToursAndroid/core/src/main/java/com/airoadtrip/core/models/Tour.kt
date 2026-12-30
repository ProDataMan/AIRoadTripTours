package com.airoadtrip.core.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Tour model representing a collection of POIs to visit.
 * Includes cost tracking for all API services.
 */
@JsonClass(generateAdapter = true)
data class Tour(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "pois") val pois: List<POI>,
    @Json(name = "createdAt") val createdAt: Long = System.currentTimeMillis(),
    @Json(name = "userInterests") val userInterests: Set<UserInterest> = emptySet(),
    @Json(name = "totalDistance") val totalDistance: Double? = null, // miles
    @Json(name = "estimatedDuration") val estimatedDuration: Int? = null, // minutes

    // Navigation and routing costs
    @Json(name = "navigationCost") val navigationCost: NavigationCost = NavigationCost(),

    // AI narration costs (aggregated from POINarration)
    @Json(name = "totalNarrationCost") val totalNarrationCost: Double = 0.0
) {
    // Computed properties for alternate naming
    val totalDistanceMiles: Double? get() = totalDistance
    val estimatedDurationMinutes: Int? get() = estimatedDuration

    /**
     * Returns the number of POIs in the tour.
     */
    fun poiCount(): Int = pois.size

    /**
     * Total API cost for this tour (Places + Navigation + AI).
     */
    fun totalCost(): Double {
        val placesTotal = pois.sumOf { it.placesApiCost.totalCost }
        return placesTotal + navigationCost.totalCost + totalNarrationCost
    }

    /**
     * Cost per POI (for pricing calculations).
     */
    fun costPerPOI(): Double {
        return if (poiCount() > 0) totalCost() / poiCount() else 0.0
    }

    /**
     * Recommended minimum price with 4x margin.
     */
    fun recommendedPrice(): Double {
        return totalCost() * 4.0
    }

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
    @Json(name = "poisVisited") val poisVisited: Int = 0,
    @Json(name = "tourId") val tourId: String? = null,
    @Json(name = "endedAt") val endedAt: Long? = null, // set whether completed or stopped early
    @Json(name = "poisTotal") val poisTotal: Int = 0,
    @Json(name = "costUsd") val costUsd: Double = 0.0 // API spend attributed to this run
) {
    /**
     * Returns whether the tour was completed.
     */
    fun isCompleted(): Boolean = completedAt != null

    /**
     * Returns whether the run is still in progress.
     */
    fun isInProgress(): Boolean = endedAt == null

    /**
     * Returns formatted completion date.
     */
    fun formattedDate(): String {
        val date = java.util.Date(startedAt)
        return java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.US).format(date)
    }
}

/**
 * Tracks Google Maps navigation and routing costs for a tour.
 * All costs in USD.
 */
@JsonClass(generateAdapter = true)
data class NavigationCost(
    @Json(name = "directionsCost") val directionsCost: Double = 0.0, // Basic directions API
    @Json(name = "distanceMatrixCost") val distanceMatrixCost: Double = 0.0, // Distance matrix for optimization
    @Json(name = "geocodingCost") val geocodingCost: Double = 0.0, // Reverse geocoding for addresses
    @Json(name = "mapLoadsCost") val mapLoadsCost: Double = 0.0, // Maps SDK loads
    @Json(name = "requestCount") val requestCount: Int = 0, // Number of API calls
    @Json(name = "lastUpdated") val lastUpdated: Long = System.currentTimeMillis()
) {
    /**
     * Total navigation cost for this tour.
     */
    val totalCost: Double
        get() = directionsCost + distanceMatrixCost + geocodingCost + mapLoadsCost

    /**
     * Records a directions API call.
     */
    fun withDirectionsRequest(hasWaypoints: Boolean = false): NavigationCost {
        val cost = if (hasWaypoints)
            APIServicePricing.GoogleMaps.DIRECTIONS_ADVANCED_PER_REQUEST
        else
            APIServicePricing.GoogleMaps.DIRECTIONS_PER_REQUEST

        return copy(
            directionsCost = directionsCost + cost,
            requestCount = requestCount + 1,
            lastUpdated = System.currentTimeMillis()
        )
    }

    /**
     * Records distance matrix API calls.
     * @param elements Number of origin-destination pairs
     */
    fun withDistanceMatrixRequest(elements: Int): NavigationCost {
        return copy(
            distanceMatrixCost = distanceMatrixCost +
                    (APIServicePricing.GoogleMaps.DISTANCE_MATRIX_PER_ELEMENT * elements),
            requestCount = requestCount + 1,
            lastUpdated = System.currentTimeMillis()
        )
    }

    /**
     * Records geocoding API calls.
     */
    fun withGeocodingRequest(count: Int = 1): NavigationCost {
        return copy(
            geocodingCost = geocodingCost +
                    (APIServicePricing.GoogleMaps.GEOCODING_PER_REQUEST * count),
            requestCount = requestCount + count,
            lastUpdated = System.currentTimeMillis()
        )
    }

    /**
     * Records map load costs.
     */
    fun withMapLoads(loadCount: Int): NavigationCost {
        return copy(
            mapLoadsCost = mapLoadsCost +
                    (APIServicePricing.GoogleMaps.DYNAMIC_MAPS_PER_LOAD * loadCount),
            lastUpdated = System.currentTimeMillis()
        )
    }
}

/**
 * Comprehensive cost breakdown for a tour.
 * Used for admin analytics.
 */
@JsonClass(generateAdapter = true)
data class TourCostBreakdown(
    @Json(name = "tourId") val tourId: String,
    @Json(name = "tourName") val name: String,
    @Json(name = "poiCount") val poiCount: Int,

    // Places API costs
    @Json(name = "placesSearchCost") val placesSearchCost: Double,
    @Json(name = "placesDetailsCost") val placesDetailsCost: Double,
    @Json(name = "placesPhotosCost") val placesPhotosCost: Double,

    // Navigation costs
    @Json(name = "directionsCost") val directionsCost: Double,
    @Json(name = "distanceMatrixCost") val distanceMatrixCost: Double,
    @Json(name = "geocodingCost") val geocodingCost: Double,
    @Json(name = "mapLoadsCost") val mapLoadsCost: Double,

    // AI costs
    @Json(name = "aiSummaryCost") val aiSummaryCost: Double,
    @Json(name = "aiDetailCost") val aiDetailCost: Double,

    // Totals
    @Json(name = "createdAt") val createdAt: Long = System.currentTimeMillis()
) {
    val totalPlacesCost: Double
        get() = placesSearchCost + placesDetailsCost + placesPhotosCost

    val totalNavigationCost: Double
        get() = directionsCost + distanceMatrixCost + geocodingCost + mapLoadsCost

    val totalAICost: Double
        get() = aiSummaryCost + aiDetailCost

    val totalCost: Double
        get() = totalPlacesCost + totalNavigationCost + totalAICost

    val costPerPOI: Double
        get() = if (poiCount > 0) totalCost / poiCount else 0.0

    val recommendedPrice: Double
        get() = totalCost * 4.0

    companion object {
        /**
         * Creates a cost breakdown from a Tour and its narrations.
         */
        fun fromTour(tour: Tour, narrations: List<POINarration>): TourCostBreakdown {
            val placesSearchCost = tour.pois.sumOf { it.placesApiCost.searchCost }
            val placesDetailsCost = tour.pois.sumOf { it.placesApiCost.detailsCost }
            val placesPhotosCost = tour.pois.sumOf { it.placesApiCost.photosCost }

            val aiSummaryCost = narrations.sumOf { it.summaryCost }
            val aiDetailCost = narrations.sumOf { it.detailCost }

            return TourCostBreakdown(
                tourId = tour.id,
                name = tour.name,
                poiCount = tour.poiCount(),
                placesSearchCost = placesSearchCost,
                placesDetailsCost = placesDetailsCost,
                placesPhotosCost = placesPhotosCost,
                directionsCost = tour.navigationCost.directionsCost,
                distanceMatrixCost = tour.navigationCost.distanceMatrixCost,
                geocodingCost = tour.navigationCost.geocodingCost,
                mapLoadsCost = tour.navigationCost.mapLoadsCost,
                aiSummaryCost = aiSummaryCost,
                aiDetailCost = aiDetailCost
            )
        }
    }
}
