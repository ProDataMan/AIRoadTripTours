package com.airoadtrip.domain.service

import com.airoadtrip.core.models.*
import com.airoadtrip.core.utils.Result

/**
 * Service for discovering POIs along a planned route.
 * Supports dynamic tour creation based on destination and route preferences.
 */
interface RoutePOIDiscoveryService {

    /**
     * Calculates route and discovers POIs along the way.
     *
     * @param origin Starting location
     * @param destination Ending location
     * @param preferences Route and detour preferences
     * @param userInterests User's interests for filtering POIs
     * @return Route information with POIs and detour suggestions
     */
    suspend fun discoverPOIsAlongRoute(
        origin: Location,
        destination: TripDestination,
        userInterests: Set<UserInterest>
    ): Result<RouteTourPlan>

    /**
     * Calculates detour time/distance for a POI from a given route.
     *
     * @param poi POI to calculate detour for
     * @param route The planned route
     * @param currentLocation Current position on route
     * @return Detour suggestion with time and distance
     */
    suspend fun calculateDetour(
        poi: POI,
        route: TourRouteInfo,
        currentLocation: Location
    ): Result<DetourSuggestion>
}

/**
 * Complete route-based tour plan with POIs and detours.
 */
data class RouteTourPlan(
    val route: TourRouteInfo,
    val routePOIs: List<POI>, // POIs directly on the route
    val detourSuggestions: List<DetourSuggestion>, // POIs requiring detour
    val estimatedDuration: Int, // Total trip duration in minutes
    val totalDistance: Double // Total trip distance in miles
)

/**
 * Route information for tour planning (distinct from NavigationService's RouteInfo).
 */
data class TourRouteInfo(
    val polyline: List<Location>, // Route path as sequence of coordinates
    val distanceMiles: Double,
    val durationMinutes: Int,
    val routeType: RouteType,
    val waypoints: List<Location> = emptyList() // Optional waypoints for multi-stop routes
)
