package com.airoadtrip.core.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Point of Interest model representing a location on a tour.
 * Matches the iOS POI model for cross-platform compatibility.
 */
@JsonClass(generateAdapter = true)
data class POI(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "category") val category: POICategory,
    @Json(name = "location") val location: Location,
    @Json(name = "description") val description: String? = null,
    @Json(name = "tags") val tags: List<String> = emptyList(),
    @Json(name = "distance") val distance: Double? = null, // miles from user
    @Json(name = "enrichmentData") val enrichmentData: Map<String, Any>? = null,
    @Json(name = "images") val images: List<String> = emptyList(),
    @Json(name = "fullDescription") val fullDescription: String? = null,
    @Json(name = "wikipediaUrl") val wikipediaUrl: String? = null
) {
    /**
     * Returns a display-friendly distance string.
     */
    fun formattedDistance(): String {
        return distance?.let { "%.1f miles".format(it) } ?: "Unknown distance"
    }

    /**
     * Returns the primary image URL if available.
     */
    fun imageUrl(): String? {
        return enrichmentData?.get("imageUrl") as? String
    }
}

/**
 * Geographic location coordinates.
 */
@JsonClass(generateAdapter = true)
data class Location(
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double
) {
    /**
     * Calculates distance to another location in miles.
     */
    fun distanceTo(other: Location): Double {
        val earthRadiusMiles = 3959.0
        val dLat = Math.toRadians(other.latitude - latitude)
        val dLon = Math.toRadians(other.longitude - longitude)

        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(latitude)) *
                Math.cos(Math.toRadians(other.latitude)) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2)

        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return earthRadiusMiles * c
    }
}

/**
 * POI category types matching iOS implementation.
 */
enum class POICategory(val displayName: String, val icon: String) {
    RESTAURANT("Restaurant", "restaurant"),
    CAFE("Cafe", "local_cafe"),
    ATTRACTION("Attraction", "attractions"),
    MUSEUM("Museum", "museum"),
    PARK("Park", "park"),
    HISTORIC("Historic Site", "account_balance"),
    WATERFALL("Waterfall", "water"),
    BEACH("Beach", "beach_access"),
    LAKE("Lake", "water"),
    HIKING("Hiking", "hiking"),
    VIEWPOINT("Scenic Viewpoint", "landscape"),
    HOTEL("Hotel", "hotel"),
    EV_CHARGER("EV Charger", "ev_station"),
    SHOPPING("Shopping", "shopping_bag"),
    ENTERTAINMENT("Entertainment", "theaters");

    companion object {
        fun fromString(value: String): POICategory {
            return values().find {
                it.name.equals(value, ignoreCase = true) ||
                it.displayName.equals(value, ignoreCase = true)
            } ?: ATTRACTION
        }
    }
}
