import Foundation
import MapKit
import AIRoadTripToursCore

/// Errors raised while planning a drive-by tour.
public enum DriveByPlanningError: LocalizedError, Sendable {
    case placeNotFound(String)
    case noRoute
    case locationUnavailable

    public var errorDescription: String? {
        switch self {
        case .placeNotFound(let query): return "Couldn't find a place called \"\(query)\"."
        case .noRoute: return "No driving route was found between those places."
        case .locationUnavailable: return "Your current location isn't available yet. Type a starting point instead."
        }
    }
}

/// Finds a driving route between two places and the points of interest along it.
///
/// Candidates come from two free sources:
/// - MapKit points of interest (parks, museums, beaches, stadiums, landmarks…)
/// - Wikipedia's geosearch, which finds things MapKit doesn't list, such as bridges, towers,
///   mountains and historic buildings, and gives each one an article to narrate from.
///
/// Visibility filtering and ordering happen afterwards in `DriveByTourPlanner`.
@available(iOS 17.0, macOS 14.0, *)
public actor RouteCorridorPOIService {

    public struct ResolvedPlace: Sendable {
        public let name: String
        public let location: GeoLocation

        public init(name: String, location: GeoLocation) {
            self.name = name
            self.location = location
        }
    }

    public struct PlannedRoute: Sendable {
        public let polyline: RoutePolyline
        public let expectedTravelTime: TimeInterval
    }

    private let urlSession: URLSession
    /// Cap on MapKit searches per plan, to stay under MapKit's request throttle.
    private let maxMapKitSearches = 30

    public init(urlSession: URLSession = .shared) {
        self.urlSession = urlSession
    }

    // MARK: - Places and routes

    /// Turns typed text ("Palace of Fine Arts", "Sausalito, CA") into a place.
    public func resolvePlace(_ query: String, near: GeoLocation? = nil) async throws -> ResolvedPlace {
        let request = MKLocalSearch.Request()
        request.naturalLanguageQuery = query
        if let near {
            request.region = MKCoordinateRegion(
                center: CLLocationCoordinate2D(latitude: near.latitude, longitude: near.longitude),
                latitudinalMeters: 200_000,
                longitudinalMeters: 200_000
            )
        }

        let search = MKLocalSearch(request: request)
        let response = try await search.start()
        guard let item = response.mapItems.first else {
            throw DriveByPlanningError.placeNotFound(query)
        }
        let coordinate = item.placemark.coordinate
        return ResolvedPlace(
            name: item.name ?? query,
            location: GeoLocation(latitude: coordinate.latitude, longitude: coordinate.longitude)
        )
    }

    /// Driving route between two locations.
    public func route(from origin: GeoLocation, to destination: GeoLocation) async throws -> PlannedRoute {
        let request = MKDirections.Request()
        request.source = MKMapItem(placemark: MKPlacemark(coordinate: CLLocationCoordinate2D(
            latitude: origin.latitude, longitude: origin.longitude
        )))
        request.destination = MKMapItem(placemark: MKPlacemark(coordinate: CLLocationCoordinate2D(
            latitude: destination.latitude, longitude: destination.longitude
        )))
        request.transportType = .automobile
        request.requestsAlternateRoutes = false

        let directions = MKDirections(request: request)
        let response = try await directions.calculate()
        guard let route = response.routes.first else { throw DriveByPlanningError.noRoute }

        let polyline = route.polyline
        let count = polyline.pointCount
        var coordinates = [CLLocationCoordinate2D](repeating: kCLLocationCoordinate2DInvalid, count: count)
        polyline.getCoordinates(&coordinates, range: NSRange(location: 0, length: count))

        let points = coordinates.map { GeoLocation(latitude: $0.latitude, longitude: $0.longitude) }
        return PlannedRoute(polyline: RoutePolyline(points: points), expectedTravelTime: route.expectedTravelTime)
    }

    // MARK: - Candidates along the route

    /// Searches around evenly spaced points along the route and returns every candidate found
    /// (unfiltered and possibly duplicated; `DriveByTourPlanner` handles both).
    public func findCandidates(
        along route: RoutePolyline,
        progress: (@Sendable (String) -> Void)? = nil
    ) async -> [POI] {
        guard route.totalMeters > 0 else { return [] }

        // Space the searches so long trips stay under the throttle, but never sparser than every 15 km.
        let spacing = min(max(3_000, route.totalMeters / Double(maxMapKitSearches)), 15_000)
        let radius = min(max(spacing * 0.75, 2_000), 10_000)
        let samples = route.sample(everyMeters: spacing)

        var candidates: [POI] = []
        for (index, sample) in samples.enumerated() {
            progress?("Looking for landmarks along the route (\(index + 1) of \(samples.count))…")

            if index < maxMapKitSearches {
                candidates += (try? await mapKitPOIs(near: sample, radiusMeters: radius)) ?? []
            }
            candidates += (try? await wikipediaPOIs(near: sample, radiusMeters: radius)) ?? []
        }
        return candidates
    }

    // MARK: - MapKit

    private func mapKitPOIs(near location: GeoLocation, radiusMeters: Double) async throws -> [POI] {
        let request = MKLocalPointsOfInterestRequest(
            center: CLLocationCoordinate2D(latitude: location.latitude, longitude: location.longitude),
            radius: radiusMeters
        )
        request.pointOfInterestFilter = MKPointOfInterestFilter(including: Self.mapKitCategories)

        let search = MKLocalSearch(request: request)
        let response = try await search.start()

        return response.mapItems.compactMap { item -> POI? in
            guard let name = item.name,
                  let mapped = Self.mapCategory(item.pointOfInterestCategory) else { return nil }
            let coordinate = item.placemark.coordinate
            return POI(
                name: name,
                category: mapped.category,
                location: GeoLocation(latitude: coordinate.latitude, longitude: coordinate.longitude),
                contact: item.url.map { POIContact(website: $0.absoluteString) },
                source: .curated,
                tags: mapped.tags.union(["mapkit"])
            )
        }
    }

    private static var mapKitCategories: [MKPointOfInterestCategory] {
        var categories: [MKPointOfInterestCategory] = [
            .amusementPark, .aquarium, .beach, .marina, .museum, .nationalPark,
            .park, .stadium, .theater, .winery, .zoo,
        ]
        if #available(iOS 18.0, macOS 15.0, *) {
            categories += [.landmark, .castle, .fortress, .nationalMonument, .planetarium]
        }
        return categories
    }

    private static func mapCategory(_ category: MKPointOfInterestCategory?) -> (category: POICategory, tags: Set<String>)? {
        guard let category else { return nil }
        if #available(iOS 18.0, macOS 15.0, *) {
            switch category {
            case .landmark: return (.attraction, ["landmark"])
            case .castle, .fortress: return (.historicSite, ["castle"])
            case .nationalMonument: return (.historicSite, ["monument", "landmark"])
            case .planetarium: return (.museum, [])
            default: break
            }
        }
        switch category {
        case .amusementPark: return (.entertainment, [])
        case .aquarium, .zoo, .winery: return (.attraction, [])
        case .beach: return (.beach, [])
        case .marina: return (.scenic, [])
        case .museum: return (.museum, [])
        case .nationalPark: return (.park, ["landmark"])
        case .park: return (.park, [])
        case .stadium: return (.entertainment, ["stadium"])
        case .theater: return (.entertainment, [])
        default: return nil
        }
    }

    // MARK: - Wikipedia geosearch

    private func wikipediaPOIs(near location: GeoLocation, radiusMeters: Double) async throws -> [POI] {
        var components = URLComponents(string: "https://en.wikipedia.org/w/api.php")!
        components.queryItems = [
            URLQueryItem(name: "action", value: "query"),
            URLQueryItem(name: "format", value: "json"),
            URLQueryItem(name: "generator", value: "geosearch"),
            URLQueryItem(name: "ggscoord", value: "\(location.latitude)|\(location.longitude)"),
            URLQueryItem(name: "ggsradius", value: "\(Int(min(radiusMeters, 10_000)))"),
            URLQueryItem(name: "ggslimit", value: "50"),
            URLQueryItem(name: "prop", value: "coordinates|description"),
        ]
        guard let url = components.url else { return [] }

        var request = URLRequest(url: url)
        request.addValue("AIRoadTripTours/1.0 (drive-by tours)", forHTTPHeaderField: "User-Agent")
        let (data, response) = try await urlSession.data(for: request)
        guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else { return [] }

        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let query = json["query"] as? [String: Any],
              let pages = query["pages"] as? [String: Any] else { return [] }

        return pages.values.compactMap { value -> POI? in
            guard let page = value as? [String: Any],
                  let title = page["title"] as? String,
                  let coordinates = (page["coordinates"] as? [[String: Any]])?.first,
                  let lat = coordinates["lat"] as? Double,
                  let lon = coordinates["lon"] as? Double else { return nil }
            let summary = page["description"] as? String ?? ""
            guard let classified = WikipediaLandmarkClassifier.classify(title: title, description: summary) else {
                return nil
            }
            return POI(
                name: title,
                description: summary.isEmpty ? nil : summary,
                category: classified.category,
                location: GeoLocation(latitude: lat, longitude: lon),
                source: .curated,
                tags: classified.tags.union(["wikipedia:\(title)"])
            )
        }
    }
}

/// Keeps only Wikipedia articles that describe something worth pointing out from a car
/// (bridges, mountains, landmarks…) and skips streets, towns, schools, companies and the like.
public enum WikipediaLandmarkClassifier {

    private static let excluded = [
        "street", "road", "highway", "avenue", "boulevard", "interstate", "freeway", "route ",
        "station", "school", "neighborhood", "neighbourhood", "census-designated", "unincorporated",
        "city in", "town in", "village in", "county in", "county seat", "company", "business", "hospital", "office building",
        "residential", "apartment", "airport", "cemetery", "river in", "creek", "electoral", "district of",
        "former ", "defunct", "demolished", "shopping", "restaurant", "hotel", "church in", "congregation",
    ]

    /// Ordered from most to least specific; the first match wins.
    private static let rules: [(keywords: [String], category: POICategory, tags: Set<String>)] = [
        (["bridge", "viaduct"], .attraction, ["bridge"]),
        (["lighthouse"], .historicSite, ["lighthouse"]),
        (["castle", "palace", "fortress", " fort "], .historicSite, ["castle", "landmark"]),
        (["mountain", "peak", "volcano", "summit", "butte", "mesa", "hill in"], .scenic, ["mountain"]),
        (["waterfall", "falls"], .waterfall, []),
        (["lake", "reservoir"], .lake, []),
        (["beach"], .beach, []),
        (["island"], .scenic, ["island"]),
        ([" bay in ", " bay of ", "inlet", "strait", "harbor", "harbour"], .scenic, ["bay"]),
        (["canyon", "gorge", "cliff", "rock formation", "natural arch", "headland", " cape "], .scenic, ["landmark"]),
        ([" dam ", " dam,", " dam in "], .attraction, ["dam"]),
        (["skyscraper", "tower"], .attraction, ["tower"]),
        (["stadium", "ballpark", "baseball park", "arena", "speedway"], .entertainment, ["stadium"]),
        (["monument", "memorial", "statue"], .historicSite, ["monument"]),
        (["cathedral", "basilica", " mission "], .historicSite, ["landmark"]),
        (["historic district", "national historic", "historic site", "historic building", "historic house"], .historicSite, []),
        (["museum", "gallery"], .museum, []),
        (["national park", "state park", "regional park", "park in", "garden"], .park, []),
        (["zoo", "aquarium", "observatory", "winery", "amusement park", "landmark"], .attraction, ["landmark"]),
        (["theatre", "theater", "concert hall", "opera"], .entertainment, []),
    ]

    public static func classify(title: String, description: String) -> (category: POICategory, tags: Set<String>)? {
        let text = " " + (description.isEmpty ? title : description).lowercased() + " "
        let titleText = " " + title.lowercased() + " "

        // A "historic district" mention should win over the generic "district" exclusion.
        let isHistoric = text.contains("historic")
        if !isHistoric, excluded.contains(where: { text.contains($0) }) { return nil }

        for rule in rules where rule.keywords.contains(where: { text.contains($0) || titleText.contains($0) }) {
            return (rule.category, rule.tags)
        }
        return nil
    }
}
