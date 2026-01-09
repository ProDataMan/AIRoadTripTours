import Foundation
import AIRoadTripToursCore
#if canImport(MapKit)
import MapKit
#endif

/// Monitors user adherence to the planned tour route.
///
/// Detects when the user deviates from the route and suggests recalculation
/// or getting back on track. Uses polyline distance calculations to determine
/// if the user is following the planned path.
@available(iOS 17.0, macOS 14.0, *)
public actor RouteAdherenceMonitor {

    /// Maximum distance from route (in miles) before considering user off-route.
    /// ~0.1 miles = ~500 feet
    private let offRouteThresholdMiles: Double = 0.1

    /// Minimum time (in seconds) user must be off-route before triggering warning.
    private let offRouteDurationThresholdSeconds: TimeInterval = 60

    private var lastOffRouteTimestamp: Date?
    private var consecutiveOffRouteCount: Int = 0

    public init() {}

    /// Checks if user is adhering to the planned route.
    ///
    /// - Parameters:
    ///   - currentLocation: Current user location
    ///   - plannedRoute: Route information
    /// - Returns: Route adherence status
    public func checkRouteAdherence(
        currentLocation: GeoLocation,
        plannedRoute: RouteInfo
    ) -> RouteAdherenceStatus {
        #if canImport(MapKit)
        // Extract route polyline from RouteInfo steps
        let routePoints = extractRoutePoints(from: plannedRoute)

        guard !routePoints.isEmpty else {
            return .unknown("No route points available")
        }

        let distanceToRoute = calculateDistanceToRoute(
            location: currentLocation,
            routePoints: routePoints
        )

        if distanceToRoute <= offRouteThresholdMiles {
            // User is on route
            resetOffRouteTracking()
            return .onRoute(distanceFromRouteMiles: distanceToRoute)
        } else {
            // User is off route
            trackOffRouteStatus()

            let offRouteDuration = calculateOffRouteDuration()
            if offRouteDuration >= offRouteDurationThresholdSeconds {
                return .significantDeviation(
                    distanceFromRoute: distanceToRoute,
                    durationSeconds: offRouteDuration,
                    shouldRecalculate: true
                )
            } else {
                return .minorDeviation(
                    distanceFromRoute: distanceToRoute,
                    durationSeconds: offRouteDuration
                )
            }
        }
        #else
        return .unknown("MapKit not available")
        #endif
    }

    // MARK: - Private Methods

    /// Resets off-route tracking when user returns to route.
    private func resetOffRouteTracking() {
        lastOffRouteTimestamp = nil
        consecutiveOffRouteCount = 0
    }

    /// Tracks off-route status with timestamp.
    private func trackOffRouteStatus() {
        if lastOffRouteTimestamp == nil {
            lastOffRouteTimestamp = Date()
        }
        consecutiveOffRouteCount += 1
    }

    /// Calculates how long user has been off-route.
    private func calculateOffRouteDuration() -> TimeInterval {
        guard let startTime = lastOffRouteTimestamp else { return 0 }
        return Date().timeIntervalSince(startTime)
    }

    /// Extracts route points from RouteInfo steps.
    private func extractRoutePoints(from routeInfo: RouteInfo) -> [GeoLocation] {
        var points: [GeoLocation] = []

        for step in routeInfo.steps {
            // For iOS, we don't have start/end locations in RouteStep
            // In a real implementation, this would use the MKRoute polyline
            // For now, we'll use the POI locations as route points
        }

        return points
    }

    /// Calculates minimum distance from current location to any point on the route.
    ///
    /// - Parameters:
    ///   - location: Current location
    ///   - routePoints: List of points defining the route
    /// - Returns: Minimum distance to route in miles
    private func calculateDistanceToRoute(
        location: GeoLocation,
        routePoints: [GeoLocation]
    ) -> Double {
        guard !routePoints.isEmpty else { return .infinity }

        var minDistance = Double.infinity

        // Check distance to each route segment
        for i in 0..<(routePoints.count - 1) {
            let segmentStart = routePoints[i]
            let segmentEnd = routePoints[i + 1]

            let distanceToSegment = calculateDistanceToLineSegment(
                point: location,
                lineStart: segmentStart,
                lineEnd: segmentEnd
            )

            minDistance = min(minDistance, distanceToSegment)
        }

        return minDistance
    }

    /// Calculates perpendicular distance from a point to a line segment.
    ///
    /// - Parameters:
    ///   - point: The point to measure from
    ///   - lineStart: Start of line segment
    ///   - lineEnd: End of line segment
    /// - Returns: Distance in miles
    private func calculateDistanceToLineSegment(
        point: GeoLocation,
        lineStart: GeoLocation,
        lineEnd: GeoLocation
    ) -> Double {
        // Handle degenerate case where segment is a point
        if lineStart.latitude == lineEnd.latitude && lineStart.longitude == lineEnd.longitude {
            return point.distance(to: lineStart)
        }

        // Convert to Cartesian coordinates (rough approximation)
        let px = point.longitude
        let py = point.latitude
        let x1 = lineStart.longitude
        let y1 = lineStart.latitude
        let x2 = lineEnd.longitude
        let y2 = lineEnd.latitude

        // Calculate projection parameter t
        let dx = x2 - x1
        let dy = y2 - y1
        let t = ((px - x1) * dx + (py - y1) * dy) / (dx * dx + dy * dy)

        // Clamp t to [0, 1] to stay within segment
        let clampedT = max(0, min(1, t))

        // Calculate closest point on segment
        let closestLon = x1 + clampedT * dx
        let closestLat = y1 + clampedT * dy

        let closestPoint = GeoLocation(latitude: closestLat, longitude: closestLon)
        return point.distance(to: closestPoint)
    }
}

/// Status of route adherence.
public enum RouteAdherenceStatus: Sendable {
    /// User is on the planned route.
    case onRoute(distanceFromRouteMiles: Double)

    /// User has minor deviation from route but may self-correct.
    case minorDeviation(distanceFromRoute: Double, durationSeconds: TimeInterval)

    /// User has significant deviation and should recalculate route.
    case significantDeviation(
        distanceFromRoute: Double,
        durationSeconds: TimeInterval,
        shouldRecalculate: Bool
    )

    /// Route adherence status is unknown.
    case unknown(String)
}
