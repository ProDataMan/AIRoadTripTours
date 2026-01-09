package com.airoadtrip.data.manager

import com.airoadtrip.core.models.Location
import com.airoadtrip.domain.service.RouteInfo
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.*

/**
 * Monitors user adherence to the planned tour route.
 *
 * Detects when the user deviates from the route and suggests recalculation
 * or getting back on track. Uses polyline distance calculations to determine
 * if the user is following the planned path.
 */
@Singleton
class RouteAdherenceMonitor @Inject constructor() {

    /**
     * Maximum distance from route (in miles) before considering user off-route.
     * ~0.1 miles = ~500 feet
     */
    private val offRouteThresholdMiles: Double = 0.1

    /**
     * Minimum time (in seconds) user must be off-route before triggering warning.
     */
    private val offRouteDurationThresholdSeconds: Long = 60

    private var lastOffRouteTimestamp: Long? = null
    private var consecutiveOffRouteCount: Int = 0

    /**
     * Checks if user is adhering to the planned route.
     *
     * @param currentLocation Current user location
     * @param plannedRoute Route information with encoded polyline
     * @return Route adherence status
     */
    fun checkRouteAdherence(
        currentLocation: Location,
        plannedRoute: RouteInfo
    ): RouteAdherenceStatus {
        val encodedPolyline = plannedRoute.encodedPolyline
            ?: return RouteAdherenceStatus.Unknown("No route polyline available")

        val routePoints = decodePolyline(encodedPolyline)
        if (routePoints.isEmpty()) {
            return RouteAdherenceStatus.Unknown("Invalid route polyline")
        }

        val distanceToRoute = calculateDistanceToRoute(currentLocation, routePoints)

        return if (distanceToRoute <= offRouteThresholdMiles) {
            // User is on route
            resetOffRouteTracking()
            RouteAdherenceStatus.OnRoute(distanceToRoute)
        } else {
            // User is off route
            trackOffRouteStatus()

            val offRouteDuration = calculateOffRouteDuration()
            if (offRouteDuration >= offRouteDurationThresholdSeconds) {
                RouteAdherenceStatus.SignificantDeviation(
                    distanceFromRoute = distanceToRoute,
                    durationSeconds = offRouteDuration,
                    shouldRecalculate = true
                )
            } else {
                RouteAdherenceStatus.MinorDeviation(
                    distanceFromRoute = distanceToRoute,
                    durationSeconds = offRouteDuration
                )
            }
        }
    }

    /**
     * Resets off-route tracking when user returns to route.
     */
    private fun resetOffRouteTracking() {
        lastOffRouteTimestamp = null
        consecutiveOffRouteCount = 0
    }

    /**
     * Tracks off-route status with timestamp.
     */
    private fun trackOffRouteStatus() {
        if (lastOffRouteTimestamp == null) {
            lastOffRouteTimestamp = System.currentTimeMillis()
        }
        consecutiveOffRouteCount++
    }

    /**
     * Calculates how long user has been off-route.
     */
    private fun calculateOffRouteDuration(): Long {
        val startTime = lastOffRouteTimestamp ?: return 0
        return (System.currentTimeMillis() - startTime) / 1000 // Convert to seconds
    }

    /**
     * Calculates minimum distance from current location to any point on the route.
     *
     * @param location Current location
     * @param routePoints List of points defining the route
     * @return Minimum distance to route in miles
     */
    private fun calculateDistanceToRoute(
        location: Location,
        routePoints: List<Location>
    ): Double {
        if (routePoints.isEmpty()) return Double.MAX_VALUE

        var minDistance = Double.MAX_VALUE

        // Check distance to each route segment
        for (i in 0 until routePoints.size - 1) {
            val segmentStart = routePoints[i]
            val segmentEnd = routePoints[i + 1]

            val distanceToSegment = calculateDistanceToLineSegment(
                point = location,
                lineStart = segmentStart,
                lineEnd = segmentEnd
            )

            minDistance = min(minDistance, distanceToSegment)
        }

        return minDistance
    }

    /**
     * Calculates perpendicular distance from a point to a line segment.
     *
     * @param point The point to measure from
     * @param lineStart Start of line segment
     * @param lineEnd End of line segment
     * @return Distance in miles
     */
    private fun calculateDistanceToLineSegment(
        point: Location,
        lineStart: Location,
        lineEnd: Location
    ): Double {
        // Handle degenerate case where segment is a point
        if (lineStart.latitude == lineEnd.latitude && lineStart.longitude == lineEnd.longitude) {
            return point.distanceTo(lineStart)
        }

        // Convert to Cartesian coordinates (very rough approximation)
        val px = point.longitude
        val py = point.latitude
        val x1 = lineStart.longitude
        val y1 = lineStart.latitude
        val x2 = lineEnd.longitude
        val y2 = lineEnd.latitude

        // Calculate projection parameter t
        val dx = x2 - x1
        val dy = y2 - y1
        val t = ((px - x1) * dx + (py - y1) * dy) / (dx * dx + dy * dy)

        // Clamp t to [0, 1] to stay within segment
        val clampedT = t.coerceIn(0.0, 1.0)

        // Calculate closest point on segment
        val closestLon = x1 + clampedT * dx
        val closestLat = y1 + clampedT * dy

        val closestPoint = Location(closestLat, closestLon)
        return point.distanceTo(closestPoint)
    }

    /**
     * Decodes a Google Maps encoded polyline into a list of locations.
     *
     * @param encoded Encoded polyline string
     * @return List of decoded locations
     */
    private fun decodePolyline(encoded: String): List<Location> {
        val poly = mutableListOf<Location>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0

        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0

            do {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)

            val dlat = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lat += dlat

            shift = 0
            result = 0

            do {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)

            val dlng = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lng += dlng

            val latitude = lat.toDouble() / 1E5
            val longitude = lng.toDouble() / 1E5
            poly.add(Location(latitude, longitude))
        }

        return poly
    }
}

/**
 * Status of route adherence.
 */
sealed class RouteAdherenceStatus {
    /**
     * User is on the planned route.
     */
    data class OnRoute(val distanceFromRouteMiles: Double) : RouteAdherenceStatus()

    /**
     * User has minor deviation from route but may self-correct.
     */
    data class MinorDeviation(
        val distanceFromRoute: Double,
        val durationSeconds: Long
    ) : RouteAdherenceStatus()

    /**
     * User has significant deviation and should recalculate route.
     */
    data class SignificantDeviation(
        val distanceFromRoute: Double,
        val durationSeconds: Long,
        val shouldRecalculate: Boolean
    ) : RouteAdherenceStatus()

    /**
     * Route adherence status is unknown.
     */
    data class Unknown(val reason: String) : RouteAdherenceStatus()
}
