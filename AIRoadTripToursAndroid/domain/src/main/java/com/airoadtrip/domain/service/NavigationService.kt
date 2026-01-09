package com.airoadtrip.domain.service

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.utils.Result

/**
 * Service for launching navigation and calculating routes.
 *
 * This interface should be implemented by the data layer using Google Maps APIs.
 */
interface NavigationService {
    /**
     * Launches Google Maps navigation to a specific POI.
     *
     * @param poi The point of interest to navigate to
     * @param travelMode Travel mode (driving, walking, bicycling, transit)
     * @return Result indicating success or failure
     */
    suspend fun navigateTo(
        poi: POI,
        travelMode: TravelMode = TravelMode.DRIVING
    ): Result<Unit>

    /**
     * Launches Google Maps navigation to a specific location.
     *
     * @param location The geographic location to navigate to
     * @param name Optional name for the destination
     * @param travelMode Travel mode (driving, walking, bicycling, transit)
     * @return Result indicating success or failure
     */
    suspend fun navigateTo(
        location: Location,
        name: String? = null,
        travelMode: TravelMode = TravelMode.DRIVING
    ): Result<Unit>

    /**
     * Fetches route information between two locations.
     *
     * @param from Starting location
     * @param to Destination location
     * @param travelMode Travel mode (driving, walking, bicycling, transit)
     * @return Route information including distance, time, and steps
     */
    suspend fun getRoute(
        from: Location,
        to: Location,
        travelMode: TravelMode = TravelMode.DRIVING
    ): Result<RouteInfo>

    /**
     * Fetches routes for multiple waypoints in sequence.
     *
     * @param from Starting location
     * @param waypoints List of POIs to visit in order
     * @param travelMode Travel mode (driving, walking, bicycling, transit)
     * @return Array of route segments between each waypoint
     */
    suspend fun getMultiStopRoute(
        from: Location,
        waypoints: List<POI>,
        travelMode: TravelMode = TravelMode.DRIVING
    ): Result<List<RouteSegment>>
}

/**
 * Travel modes supported by Google Maps Directions API.
 */
enum class TravelMode {
    DRIVING,
    WALKING,
    BICYCLING,
    TRANSIT
}

/**
 * Information about a calculated route.
 */
data class RouteInfo(
    /** Total distance in miles */
    val distanceMiles: Double,
    /** Expected travel time in seconds */
    val durationSeconds: Long,
    /** Step-by-step instructions */
    val steps: List<RouteStep>,
    /** Polyline encoded route path */
    val encodedPolyline: String? = null,
    /** Traffic delay in seconds (if available) */
    val trafficDelaySeconds: Long? = null
)

/**
 * A single step in a route.
 */
data class RouteStep(
    /** Human-readable instructions for this step */
    val instructions: String,
    /** Distance for this step in miles */
    val distanceMiles: Double,
    /** Duration for this step in seconds */
    val durationSeconds: Long,
    /** Start location of this step */
    val startLocation: Location,
    /** End location of this step */
    val endLocation: Location
)

/**
 * A segment of a multi-stop route.
 */
data class RouteSegment(
    /** Destination POI for this segment */
    val toPOI: POI,
    /** Route information for this segment */
    val routeInfo: RouteInfo
)

/**
 * Errors that can occur during navigation.
 */
sealed class NavigationException(message: String) : Exception(message) {
    object NoRouteFound : NavigationException("No route could be found to the destination")
    object InvalidLocation : NavigationException("The location is invalid")
    object NavigationUnavailable : NavigationException("Navigation is not available")
    data class ApiError(val reason: String) : NavigationException("Navigation API error: $reason")
}
