package com.airoadtrip.core.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Route-based tour preferences for dynamic POI discovery.
 * Defines how POIs should be discovered along a planned route.
 */
@JsonClass(generateAdapter = true)
data class RoutePreferences(
    @Json(name = "routeType") val routeType: RouteType = RouteType.FASTEST,
    @Json(name = "maxDetourMinutes") val maxDetourMinutes: Int = 10,
    @Json(name = "detourWorthyCategories") val detourWorthyCategories: Map<POICategory, Int> = emptyMap()
) {
    /**
     * Returns whether a category is worth detouring for and the max detour time.
     */
    fun getDetourTimeForCategory(category: POICategory): Int? {
        return detourWorthyCategories[category]
    }

    /**
     * Returns whether any category is worth detouring for.
     */
    fun hasDetourPreferences(): Boolean = detourWorthyCategories.isNotEmpty()
}

/**
 * Route type preference for trip planning.
 */
enum class RouteType(val displayName: String, val description: String) {
    FASTEST("Fastest Route", "Get there quickly via highways and direct routes"),
    SCENIC("Most Scenic", "Beautiful views and scenic byways, even if it takes longer"),
    BALANCED("Balanced", "Mix of speed and scenery");

    companion object {
        fun fromString(value: String): RouteType {
            return values().find {
                it.name.equals(value, ignoreCase = true) ||
                it.displayName.equals(value, ignoreCase = true)
            } ?: FASTEST
        }
    }
}

/**
 * Represents a destination for route-based tour planning.
 */
@JsonClass(generateAdapter = true)
data class TripDestination(
    @Json(name = "name") val name: String,
    @Json(name = "location") val location: Location,
    @Json(name = "preferences") val preferences: RoutePreferences = RoutePreferences()
)

/**
 * Detour suggestion for a POI along the route.
 */
@JsonClass(generateAdapter = true)
data class DetourSuggestion(
    @Json(name = "poi") val poi: POI,
    @Json(name = "detourMinutes") val detourMinutes: Int,
    @Json(name = "detourMiles") val detourMiles: Double,
    @Json(name = "isWorthwhile") val isWorthwhile: Boolean // Based on user's detour preferences
) {
    /**
     * Returns a user-friendly description of the detour.
     */
    fun formattedDetour(): String {
        return "$detourMinutes min detour (${String.format("%.1f", detourMiles)} mi)"
    }
}
