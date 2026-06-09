import Foundation
import CoreLocation
import AIRoadTripToursCore

/// Route type preference for trip planning.
public enum RouteType: String, Codable, CaseIterable, Identifiable, Sendable {
    case fastest = "FASTEST"
    case scenic = "SCENIC"
    case balanced = "BALANCED"

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .fastest: return "Fastest Route"
        case .scenic: return "Most Scenic"
        case .balanced: return "Balanced"
        }
    }

    public var description: String {
        switch self {
        case .fastest: return "Get there quickly via highways and direct routes"
        case .scenic: return "Beautiful views and scenic byways, even if it takes longer"
        case .balanced: return "Mix of speed and scenery"
        }
    }
}

/// Route-based tour preferences for dynamic POI discovery.
/// Defines how POIs should be discovered along a planned route.
public struct RoutePreferences: Codable, Equatable, Sendable {
    public let routeType: RouteType
    public let maxDetourMinutes: Int
    public let detourWorthyCategories: [POICategory: Int]

    public init(
        routeType: RouteType = .fastest,
        maxDetourMinutes: Int = 10,
        detourWorthyCategories: [POICategory: Int] = [:]
    ) {
        self.routeType = routeType
        self.maxDetourMinutes = maxDetourMinutes
        self.detourWorthyCategories = detourWorthyCategories
    }

    /// Returns whether a category is worth detouring for and the max detour time.
    public func detourTime(for category: POICategory) -> Int? {
        return detourWorthyCategories[category]
    }

    /// Returns whether any category is worth detouring for.
    public var hasDetourPreferences: Bool {
        return !detourWorthyCategories.isEmpty
    }
}

/// Represents a destination for route-based tour planning.
public struct TripDestination: Codable, Equatable, Sendable {
    public let name: String
    public let location: CLLocationCoordinate2D
    public let preferences: RoutePreferences

    public init(
        name: String,
        location: CLLocationCoordinate2D,
        preferences: RoutePreferences = RoutePreferences()
    ) {
        self.name = name
        self.location = location
        self.preferences = preferences
    }
}

/// Detour suggestion for a POI along the route.
public struct DetourSuggestion: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let poi: POI
    public let detourMinutes: Int
    public let detourMiles: Double
    public let isWorthwhile: Bool

    public init(
        poi: POI,
        detourMinutes: Int,
        detourMiles: Double,
        isWorthwhile: Bool
    ) {
        self.id = poi.id.uuidString
        self.poi = poi
        self.detourMinutes = detourMinutes
        self.detourMiles = detourMiles
        self.isWorthwhile = isWorthwhile
    }

    /// Returns a user-friendly description of the detour.
    public var formattedDetour: String {
        return "\(detourMinutes) min detour (\(String(format: "%.1f", detourMiles)) mi)"
    }
}

/// Route information from navigation service.
public struct RouteInfo: Codable, Equatable, Sendable {
    public let polyline: [CLLocationCoordinate2D]
    public let distanceMiles: Double
    public let durationMinutes: Int
    public let routeType: RouteType
    public let waypoints: [CLLocationCoordinate2D]

    public init(
        polyline: [CLLocationCoordinate2D],
        distanceMiles: Double,
        durationMinutes: Int,
        routeType: RouteType,
        waypoints: [CLLocationCoordinate2D] = []
    ) {
        self.polyline = polyline
        self.distanceMiles = distanceMiles
        self.durationMinutes = durationMinutes
        self.routeType = routeType
        self.waypoints = waypoints
    }
}

/// Complete route-based tour plan with POIs and detours.
public struct RouteTourPlan: Codable, Equatable, Sendable {
    public let route: RouteInfo
    public let routePOIs: [POI]
    public let detourSuggestions: [DetourSuggestion]
    public let estimatedDuration: Int
    public let totalDistance: Double

    public init(
        route: RouteInfo,
        routePOIs: [POI],
        detourSuggestions: [DetourSuggestion],
        estimatedDuration: Int,
        totalDistance: Double
    ) {
        self.route = route
        self.routePOIs = routePOIs
        self.detourSuggestions = detourSuggestions
        self.estimatedDuration = estimatedDuration
        self.totalDistance = totalDistance
    }

    /// All POIs (on-route + detours)
    public var allPOIs: [POI] {
        return routePOIs + detourSuggestions.map { $0.poi }
    }
}

// MARK: - Codable Conformance for CLLocationCoordinate2D

extension CLLocationCoordinate2D: Codable {
    enum CodingKeys: String, CodingKey {
        case latitude
        case longitude
    }

    public func encode(to encoder: Encoder) throws {
        var container = encoder.container(keyedBy: CodingKeys.self)
        try container.encode(latitude, forKey: .latitude)
        try container.encode(longitude, forKey: .longitude)
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        let latitude = try container.decode(Double.self, forKey: .latitude)
        let longitude = try container.decode(Double.self, forKey: .longitude)
        self.init(latitude: latitude, longitude: longitude)
    }
}

extension CLLocationCoordinate2D: Equatable, @unchecked Sendable {
    public static func == (lhs: CLLocationCoordinate2D, rhs: CLLocationCoordinate2D) -> Bool {
        return lhs.latitude == rhs.latitude && lhs.longitude == rhs.longitude
    }
}
