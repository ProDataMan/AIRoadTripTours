package com.airoadtrip.data.service

import android.util.Log
import com.airoadtrip.core.models.*
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.repository.POIRepository
import com.airoadtrip.domain.repository.CacheStrategy
import com.airoadtrip.domain.service.RoutePOIDiscoveryService
import com.airoadtrip.domain.service.TourRouteInfo
import com.airoadtrip.domain.service.RouteTourPlan
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.*

/**
 * Implementation of RoutePOIDiscoveryService using Google Directions API.
 * Discovers POIs along a route corridor with configurable detour preferences.
 */
@Singleton
class RoutePOIDiscoveryServiceImpl @Inject constructor(
    private val poiRepository: POIRepository
    // TODO: Inject Google Directions API client when available
) : RoutePOIDiscoveryService {

    override suspend fun discoverPOIsAlongRoute(
        origin: Location,
        destination: TripDestination,
        userInterests: Set<UserInterest>
    ): Result<RouteTourPlan> {
        return try {
            // Step 1: Calculate route based on preferences
            val route = calculateRoute(origin, destination.location, destination.preferences.routeType)

            // Step 2: Create route corridor (buffer zone around route)
            val corridorRadiusMiles = destination.preferences.maxDetourMinutes * 0.75 // ~45mph avg

            // Step 3: Get user's preferred categories from interests
            val preferredCategories = userInterests.flatMap { it.toPOICategories() }.toSet()

            // Step 4: Discover POIs along route corridor
            val allPOIs = mutableListOf<POI>()

            // Sample route at intervals to search for POIs
            val searchPoints = sampleRoutePoints(route.polyline, intervalMiles = 10.0)

            for (point in searchPoints) {
                val poisResult = poiRepository.getPOIsNear(
                    location = point,
                    radius = (corridorRadiusMiles * 1609.34).toInt(), // Convert miles to meters
                    categories = preferredCategories,
                    strategy = CacheStrategy.CacheFirst
                )

                if (poisResult is Result.Success) {
                    allPOIs.addAll(poisResult.data)
                }
            }

            // Remove duplicates (POIs found in multiple searches)
            val uniquePOIs = allPOIs.distinctBy { it.id }

            // Step 5: Categorize POIs into on-route vs detours
            val (routePOIs, detourPOIs) = categorizePOIs(
                pois = uniquePOIs,
                route = route,
                maxDetourMiles = corridorRadiusMiles
            )

            // Step 6: Calculate detour suggestions
            val detourSuggestions = detourPOIs.mapNotNull { poi ->
                val detourResult = calculateDetour(poi, route, origin)
                if (detourResult is Result.Success) {
                    // Check if detour is worthwhile based on preferences
                    val isWorthwhile = isDetourWorthwhile(
                        poi = poi,
                        detourMinutes = detourResult.data.detourMinutes,
                        preferences = destination.preferences
                    )
                    detourResult.data.copy(isWorthwhile = isWorthwhile)
                } else {
                    null
                }
            }.sortedBy { it.detourMinutes }

            val plan = RouteTourPlan(
                route = route,
                routePOIs = routePOIs,
                detourSuggestions = detourSuggestions,
                estimatedDuration = route.durationMinutes,
                totalDistance = route.distanceMiles
            )

            Result.success(plan)

        } catch (e: Exception) {
            Log.e(TAG, "Failed to discover POIs along route", e)
            Result.error(Exception("Failed to plan route tour: ${e.message}", e))
        }
    }

    override suspend fun calculateDetour(
        poi: POI,
        route: TourRouteInfo,
        currentLocation: Location
    ): Result<DetourSuggestion> {
        return try {
            // Find closest point on route to POI
            val closestPoint = findClosestPointOnRoute(poi.location, route.polyline)

            // Calculate detour distance and time
            val detourDistance = currentLocation.distanceTo(poi.location) +
                                poi.location.distanceTo(closestPoint) -
                                currentLocation.distanceTo(closestPoint)

            // Estimate detour time (assuming 45mph average)
            val detourMinutes = ((detourDistance / 45.0) * 60.0).toInt()

            val suggestion = DetourSuggestion(
                poi = poi,
                detourMinutes = detourMinutes,
                detourMiles = detourDistance,
                isWorthwhile = false // Will be set by caller
            )

            Result.success(suggestion)

        } catch (e: Exception) {
            Result.error(Exception("Failed to calculate detour: ${e.message}", e))
        }
    }

    /**
     * Calculates route using Google Directions API.
     * TODO: Replace with actual Google Directions API call.
     */
    private fun calculateRoute(
        origin: Location,
        destination: Location,
        routeType: RouteType
    ): TourRouteInfo {
        // For now, create a simple direct route
        // TODO: Use Google Directions API with route preferences
        val distance = origin.distanceTo(destination)
        val duration = ((distance / 60.0) * 60.0).toInt() // ~60mph highway average

        return TourRouteInfo(
            polyline = listOf(origin, destination), // TODO: Get actual polyline from API
            distanceMiles = distance,
            durationMinutes = duration,
            routeType = routeType
        )
    }

    /**
     * Samples points along route at regular intervals.
     */
    private fun sampleRoutePoints(polyline: List<Location>, intervalMiles: Double): List<Location> {
        if (polyline.size < 2) return polyline

        val points = mutableListOf<Location>()
        points.add(polyline.first())

        var accumulatedDistance = 0.0

        for (i in 1 until polyline.size) {
            val segmentDistance = polyline[i - 1].distanceTo(polyline[i])
            accumulatedDistance += segmentDistance

            if (accumulatedDistance >= intervalMiles) {
                points.add(polyline[i])
                accumulatedDistance = 0.0
            }
        }

        if (points.last() != polyline.last()) {
            points.add(polyline.last())
        }

        return points
    }

    /**
     * Categorizes POIs into those on the route vs requiring detours.
     */
    private fun categorizePOIs(
        pois: List<POI>,
        route: TourRouteInfo,
        maxDetourMiles: Double
    ): Pair<List<POI>, List<POI>> {
        val routePOIs = mutableListOf<POI>()
        val detourPOIs = mutableListOf<POI>()

        for (poi in pois) {
            val closestPoint = findClosestPointOnRoute(poi.location, route.polyline)
            val distanceToRoute = poi.location.distanceTo(closestPoint)

            if (distanceToRoute <= 0.5) { // Within 0.5 miles = on route
                routePOIs.add(poi)
            } else if (distanceToRoute <= maxDetourMiles) {
                detourPOIs.add(poi)
            }
        }

        return Pair(routePOIs, detourPOIs)
    }

    /**
     * Finds the closest point on the route to a given location.
     */
    private fun findClosestPointOnRoute(location: Location, polyline: List<Location>): Location {
        if (polyline.isEmpty()) return location
        if (polyline.size == 1) return polyline.first()

        var closestPoint = polyline.first()
        var minDistance = location.distanceTo(closestPoint)

        for (i in 1 until polyline.size) {
            val distance = location.distanceTo(polyline[i])
            if (distance < minDistance) {
                minDistance = distance
                closestPoint = polyline[i]
            }
        }

        return closestPoint
    }

    /**
     * Determines if a detour is worthwhile based on user preferences.
     */
    private fun isDetourWorthwhile(
        poi: POI,
        detourMinutes: Int,
        preferences: RoutePreferences
    ): Boolean {
        val categoryMaxDetour = preferences.getDetourTimeForCategory(poi.category)

        // If category has specific detour preference, check against it
        if (categoryMaxDetour != null) {
            return detourMinutes <= categoryMaxDetour
        }

        // Otherwise, check against general max detour
        return detourMinutes <= preferences.maxDetourMinutes
    }

    companion object {
        private const val TAG = "RoutePOIDiscoveryService"
    }
}
