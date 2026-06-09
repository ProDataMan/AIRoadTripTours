import Foundation
import CoreLocation
import MapKit
import AIRoadTripToursCore
import AIRoadTripToursServices

/// Service for discovering POIs along a planned route.
/// Supports dynamic tour creation based on destination and route preferences.
public actor RoutePOIDiscoveryService {
    private let poiRepository: POIRepository

    public init(poiRepository: POIRepository) {
        self.poiRepository = poiRepository
    }

    /// Calculates route and discovers POIs along the way.
    ///
    /// - Parameters:
    ///   - origin: Starting location
    ///   - destination: Ending location with preferences
    ///   - userInterests: User's interests for filtering POIs
    /// - Returns: Route information with POIs and detour suggestions
    public func discoverPOIsAlongRoute(
        origin: CLLocationCoordinate2D,
        destination: TripDestination,
        userInterests: Set<UserInterest>
    ) async throws -> RouteTourPlan {
        // Step 1: Calculate route based on preferences
        let route = try await calculateRoute(
            origin: origin,
            destination: destination.location,
            routeType: destination.preferences.routeType
        )

        // Step 2: Create route corridor (buffer zone around route)
        let corridorRadiusMiles = Double(destination.preferences.maxDetourMinutes) * 0.75 // ~45mph avg

        // Step 3: Get user's preferred categories from interests
        let interestCategories = Set(userInterests.map { $0.category })
        let preferredCategories = Set(POICategory.allCases.filter { poiCategory in
            !poiCategory.relatedInterests.isDisjoint(with: interestCategories)
        })

        // Step 4: Discover POIs along route corridor
        var allPOIs: [POI] = []

        // Sample route at intervals to search for POIs
        let searchPoints = sampleRoutePoints(polyline: route.polyline, intervalMiles: 10.0)

        for point in searchPoints {
            let radiusMiles = corridorRadiusMiles
            let pointLocation = GeoLocation(
                latitude: point.latitude,
                longitude: point.longitude,
                address: nil
            )
            let pois = try await poiRepository.findNearby(
                location: pointLocation,
                radiusMiles: radiusMiles,
                categories: preferredCategories
            )
            allPOIs.append(contentsOf: pois)
        }

        // Remove duplicates (POIs found in multiple searches)
        let uniquePOIs = removeDuplicates(pois: allPOIs)

        // Step 5: Categorize POIs into on-route vs detours
        let (routePOIs, detourPOIs) = categorizePOIs(
            pois: uniquePOIs,
            route: route,
            maxDetourMiles: corridorRadiusMiles
        )

        // Step 6: Calculate detour suggestions
        let detourSuggestions = await calculateDetourSuggestions(
            pois: detourPOIs,
            route: route,
            origin: origin,
            preferences: destination.preferences
        )

        return RouteTourPlan(
            route: route,
            routePOIs: routePOIs,
            detourSuggestions: detourSuggestions.sorted { $0.detourMinutes < $1.detourMinutes },
            estimatedDuration: route.durationMinutes,
            totalDistance: route.distanceMiles
        )
    }

    /// Calculates detour time/distance for a POI from a given route.
    ///
    /// - Parameters:
    ///   - poi: POI to calculate detour for
    ///   - route: The planned route
    ///   - currentLocation: Current position on route
    /// - Returns: Detour suggestion with time and distance
    public func calculateDetour(
        poi: POI,
        route: RouteInfo,
        currentLocation: CLLocationCoordinate2D
    ) async -> DetourSuggestion {
        // Find closest point on route to POI
        let closestPoint = findClosestPointOnRoute(location: poi.location.coordinate, polyline: route.polyline)

        // Calculate detour distance and time
        let detourDistance = currentLocation.distance(to: poi.location.coordinate) +
                            poi.location.coordinate.distance(to: closestPoint) -
                            currentLocation.distance(to: closestPoint)

        // Estimate detour time (assuming 45mph average)
        let detourMinutes = Int((detourDistance / 45.0) * 60.0)

        return DetourSuggestion(
            poi: poi,
            detourMinutes: detourMinutes,
            detourMiles: detourDistance,
            isWorthwhile: false // Will be set by caller
        )
    }

    // MARK: - Private Methods

    /// Calculates route using MapKit Directions.
    private func calculateRoute(
        origin: CLLocationCoordinate2D,
        destination: CLLocationCoordinate2D,
        routeType: RouteType
    ) async throws -> RouteInfo {
        let request = MKDirections.Request()
        request.source = MKMapItem(placemark: MKPlacemark(coordinate: origin))
        request.destination = MKMapItem(placemark: MKPlacemark(coordinate: destination))
        request.transportType = .automobile

        // Configure route type preferences
        switch routeType {
        case .fastest:
            request.requestsAlternateRoutes = false
        case .scenic:
            // Request alternate routes and prefer scenic options
            request.requestsAlternateRoutes = true
        case .balanced:
            request.requestsAlternateRoutes = true
        }

        let directions = MKDirections(request: request)
        let response = try await directions.calculate()

        guard let route = response.routes.first else {
            throw RoutePOIDiscoveryError.noRouteFound
        }

        // Extract polyline coordinates
        let polylinePoints = route.polyline.coordinates

        // Calculate distance in miles
        let distanceMiles = route.distance / 1609.34

        // Calculate duration in minutes
        let durationMinutes = Int(route.expectedTravelTime / 60.0)

        return RouteInfo(
            polyline: polylinePoints,
            distanceMiles: distanceMiles,
            durationMinutes: durationMinutes,
            routeType: routeType,
            waypoints: []
        )
    }

    /// Samples points along route at regular intervals.
    private func sampleRoutePoints(polyline: [CLLocationCoordinate2D], intervalMiles: Double) -> [CLLocationCoordinate2D] {
        guard polyline.count >= 2 else { return polyline }

        var points: [CLLocationCoordinate2D] = [polyline.first!]
        var accumulatedDistance = 0.0

        for i in 1..<polyline.count {
            let segmentDistance = polyline[i-1].distance(to: polyline[i])
            accumulatedDistance += segmentDistance

            if accumulatedDistance >= intervalMiles {
                points.append(polyline[i])
                accumulatedDistance = 0.0
            }
        }

        if points.last != polyline.last {
            points.append(polyline.last!)
        }

        return points
    }

    /// Categorizes POIs into those on the route vs requiring detours.
    private func categorizePOIs(
        pois: [POI],
        route: RouteInfo,
        maxDetourMiles: Double
    ) -> (routePOIs: [POI], detourPOIs: [POI]) {
        var routePOIs: [POI] = []
        var detourPOIs: [POI] = []

        for poi in pois {
            let closestPoint = findClosestPointOnRoute(location: poi.location.coordinate, polyline: route.polyline)
            let distanceToRoute = poi.location.coordinate.distance(to: closestPoint)

            if distanceToRoute <= 0.5 { // Within 0.5 miles = on route
                routePOIs.append(poi)
            } else if distanceToRoute <= maxDetourMiles {
                detourPOIs.append(poi)
            }
        }

        return (routePOIs, detourPOIs)
    }

    /// Finds the closest point on the route to a given location.
    private func findClosestPointOnRoute(location: CLLocationCoordinate2D, polyline: [CLLocationCoordinate2D]) -> CLLocationCoordinate2D {
        guard !polyline.isEmpty else { return location }
        guard polyline.count > 1 else { return polyline.first! }

        var closestPoint = polyline.first!
        var minDistance = location.distance(to: closestPoint)

        for point in polyline.dropFirst() {
            let distance = location.distance(to: point)
            if distance < minDistance {
                minDistance = distance
                closestPoint = point
            }
        }

        return closestPoint
    }

    /// Calculates detour suggestions for POIs.
    private func calculateDetourSuggestions(
        pois: [POI],
        route: RouteInfo,
        origin: CLLocationCoordinate2D,
        preferences: RoutePreferences
    ) async -> [DetourSuggestion] {
        var suggestions: [DetourSuggestion] = []

        for poi in pois {
            let detourSuggestion = await calculateDetour(poi: poi, route: route, currentLocation: origin)

            let isWorthwhile = isDetourWorthwhile(
                poi: poi,
                detourMinutes: detourSuggestion.detourMinutes,
                preferences: preferences
            )

            let updatedSuggestion = DetourSuggestion(
                poi: poi,
                detourMinutes: detourSuggestion.detourMinutes,
                detourMiles: detourSuggestion.detourMiles,
                isWorthwhile: isWorthwhile
            )

            suggestions.append(updatedSuggestion)
        }

        return suggestions
    }

    /// Determines if a detour is worthwhile based on user preferences.
    private func isDetourWorthwhile(
        poi: POI,
        detourMinutes: Int,
        preferences: RoutePreferences
    ) -> Bool {
        // If category has specific detour preference, check against it
        if let categoryMaxDetour = preferences.detourTime(for: poi.category) {
            return detourMinutes <= categoryMaxDetour
        }

        // Otherwise, check against general max detour
        return detourMinutes <= preferences.maxDetourMinutes
    }

    /// Removes duplicate POIs based on proximity and name.
    private func removeDuplicates(pois: [POI]) -> [POI] {
        var unique: [POI] = []

        for poi in pois {
            let isDuplicate = unique.contains { existing in
                // Consider duplicates if within 50 meters and same name
                let distance = existing.location.coordinate.distance(to: poi.location.coordinate)
                return distance < 0.031 && // 50 meters in miles
                       existing.name.lowercased() == poi.name.lowercased()
            }

            if !isDuplicate {
                unique.append(poi)
            }
        }

        return unique
    }
}

// MARK: - Errors

public enum RoutePOIDiscoveryError: LocalizedError {
    case noRouteFound
    case invalidLocation

    public var errorDescription: String? {
        switch self {
        case .noRouteFound:
            return "Could not find a route to the destination"
        case .invalidLocation:
            return "Invalid location coordinates"
        }
    }
}

// MARK: - MKPolyline Extension

extension MKPolyline {
    /// Converts MKPolyline to array of coordinates
    var coordinates: [CLLocationCoordinate2D] {
        var coords = [CLLocationCoordinate2D](repeating: kCLLocationCoordinate2DInvalid, count: pointCount)
        getCoordinates(&coords, range: NSRange(location: 0, length: pointCount))
        return coords
    }
}

// MARK: - CLLocationCoordinate2D Extension

extension CLLocationCoordinate2D {
    /// Calculates distance in miles between two coordinates
    func distance(to coordinate: CLLocationCoordinate2D) -> Double {
        let from = CLLocation(latitude: self.latitude, longitude: self.longitude)
        let to = CLLocation(latitude: coordinate.latitude, longitude: coordinate.longitude)
        let distanceMeters = from.distance(from: to)
        return distanceMeters / 1609.34 // Convert to miles
    }
}
