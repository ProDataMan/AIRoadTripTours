import Foundation

/// Decides whether a point of interest can be seen from the road.
///
/// This is a distance heuristic, not a line-of-sight model: it does not know about hills,
/// buildings or trees. Big things (bridges, mountains, landmarks, lakes) count as visible from
/// much farther away than a café. Distances are the maximum perpendicular offset from the route.
public struct RoadsideVisibility: Sendable {
    public var maxOffsetMeters: [POICategory: Double]
    /// Tag-based overrides (matched against `POI.tags`, case-insensitive). The largest match wins.
    public var tagOffsetMeters: [String: Double]

    public init(maxOffsetMeters: [POICategory: Double], tagOffsetMeters: [String: Double]) {
        self.maxOffsetMeters = maxOffsetMeters
        self.tagOffsetMeters = tagOffsetMeters
    }

    public static let `default` = RoadsideVisibility(
        maxOffsetMeters: [
            .scenic: 2_000,
            .lake: 1_500,
            .beach: 800,
            .waterfall: 600,
            .attraction: 500,
            .historicSite: 400,
            .park: 400,
            .hiking: 300,
            .museum: 250,
            .entertainment: 250,
            .restaurant: 80,
            .cafe: 80,
            .shopping: 80,
            .hotel: 80,
            .evCharger: 60,
        ],
        tagOffsetMeters: [
            "mountain": 15_000,
            "volcano": 15_000,
            "bridge": 3_000,
            "tower": 2_000,
            "skyscraper": 2_000,
            "lighthouse": 2_000,
            "dam": 1_500,
            "castle": 1_500,
            "stadium": 1_200,
            "landmark": 1_200,
            "monument": 800,
            "island": 5_000,
            "bay": 3_000,
        ]
    )

    /// How far from the road (meters) this POI can still be seen.
    public func viewDistanceMeters(for poi: POI) -> Double {
        var distance = maxOffsetMeters[poi.category] ?? 150
        for tag in poi.tags {
            if let override = tagOffsetMeters[tag.lowercased()] {
                distance = max(distance, override)
            }
        }
        return distance
    }

    public func isVisible(_ poi: POI, offsetMeters: Double) -> Bool {
        offsetMeters <= viewDistanceMeters(for: poi)
    }
}

/// Stable identity for a place across searches, so saved narration can be found again.
///
/// MapKit and Wikipedia give a place a fresh `UUID` on every search, so the UUID cannot be the key.
/// Two POIs are the same place when their normalized names match and they are within
/// `matchRadiusMeters` of each other.
public struct POIKey: Hashable, Codable, Sendable, CustomStringConvertible {
    public let normalizedName: String

    public static let matchRadiusMeters: Double = 750

    public init(name: String) {
        self.normalizedName = POIKey.normalize(name)
    }

    public init(poi: POI) {
        self.init(name: poi.name)
    }

    public var description: String { normalizedName }

    /// Lowercases, strips accents, punctuation and a leading "the".
    public static func normalize(_ name: String) -> String {
        let folded = name.folding(options: [.caseInsensitive, .diacriticInsensitive], locale: Locale(identifier: "en_US"))
        let scalars = folded.unicodeScalars.map { CharacterSet.alphanumerics.contains($0) ? Character($0) : " " }
        var words = String(scalars).split(separator: " ").map(String.init)
        if words.first == "the", words.count > 1 { words.removeFirst() }
        return words.joined(separator: " ")
    }
}

/// One place the driver will pass.
public struct DriveByStop: Identifiable, Codable, Sendable, Hashable {
    public var id: UUID { poi.id }
    public let poi: POI
    public let key: POIKey
    public let alongRouteMeters: Double
    public let offsetMeters: Double
    public let side: RoadSide

    public init(poi: POI, alongRouteMeters: Double, offsetMeters: Double, side: RoadSide) {
        self.poi = poi
        self.key = POIKey(poi: poi)
        self.alongRouteMeters = alongRouteMeters
        self.offsetMeters = offsetMeters
        self.side = side
    }

    public static func == (lhs: DriveByStop, rhs: DriveByStop) -> Bool { lhs.id == rhs.id }
    public func hash(into hasher: inout Hasher) { hasher.combine(id) }
}

/// A planned drive from A to B and the visible places along it, in the order they are passed.
public struct DriveByTourPlan: Codable, Sendable {
    public let originName: String
    public let destinationName: String
    public let route: RoutePolyline
    /// Expected travel time from the routing service, in seconds.
    public let expectedTravelTime: TimeInterval
    public let stops: [DriveByStop]
    /// Places that were found near the route but judged not visible from the road.
    public let hiddenCandidateCount: Int

    public init(
        originName: String,
        destinationName: String,
        route: RoutePolyline,
        expectedTravelTime: TimeInterval,
        stops: [DriveByStop],
        hiddenCandidateCount: Int
    ) {
        self.originName = originName
        self.destinationName = destinationName
        self.route = route
        self.expectedTravelTime = expectedTravelTime
        self.stops = stops
        self.hiddenCandidateCount = hiddenCandidateCount
    }

    /// Average speed implied by the routing estimate (meters per second), with a sane floor.
    public var averageSpeedMetersPerSecond: Double {
        guard expectedTravelTime > 0 else { return 15 }
        return max(route.totalMeters / expectedTravelTime, 5)
    }

    public var tourTitle: String { "your drive to \(destinationName)" }
}

/// Builds a `DriveByTourPlan` from a route and candidate POIs.
public enum DriveByTourPlanner {

    /// - Parameters:
    ///   - route: The driving route.
    ///   - candidates: POIs found near the route (any source, duplicates allowed).
    ///   - visibility: Which places count as visible from the road.
    ///   - minimumSpacingMeters: When two stops are closer than this along the route, keep the more notable one,
    ///     so narrations do not pile on top of each other.
    ///   - maximumStops: Cap on the number of stops, keeping the most notable.
    public static func plan(
        originName: String,
        destinationName: String,
        route: RoutePolyline,
        expectedTravelTime: TimeInterval,
        candidates: [POI],
        visibility: RoadsideVisibility = .default,
        minimumSpacingMeters: Double = 500,
        maximumStops: Int = 60
    ) -> DriveByTourPlan {
        var visible: [DriveByStop] = []
        var hidden = 0

        for poi in deduplicate(candidates) {
            guard let projection = route.project(poi.location) else { continue }
            guard visibility.isVisible(poi, offsetMeters: projection.offsetMeters) else {
                hidden += 1
                continue
            }
            visible.append(DriveByStop(
                poi: poi,
                alongRouteMeters: projection.alongRouteMeters,
                offsetMeters: projection.offsetMeters,
                side: projection.side
            ))
        }

        visible.sort { $0.alongRouteMeters < $1.alongRouteMeters }

        // Thin out clusters: keep the more notable stop when two are too close together.
        var spaced: [DriveByStop] = []
        for stop in visible {
            if let last = spaced.last, stop.alongRouteMeters - last.alongRouteMeters < minimumSpacingMeters {
                if notability(stop.poi) > notability(last.poi) {
                    spaced[spaced.count - 1] = stop
                }
                hidden += 1
                continue
            }
            spaced.append(stop)
        }

        if spaced.count > maximumStops {
            let keep = Set(spaced.sorted { notability($0.poi) > notability($1.poi) }.prefix(maximumStops).map(\.id))
            hidden += spaced.count - keep.count
            spaced = spaced.filter { keep.contains($0.id) }
        }

        return DriveByTourPlan(
            originName: originName,
            destinationName: destinationName,
            route: route,
            expectedTravelTime: expectedTravelTime,
            stops: spaced,
            hiddenCandidateCount: hidden
        )
    }

    /// Merges POIs that are the same place reported twice (for example by MapKit and Wikipedia),
    /// preferring the copy with more information.
    public static func deduplicate(_ pois: [POI]) -> [POI] {
        var result: [POI] = []
        for poi in pois {
            let key = POIKey(poi: poi)
            if let index = result.firstIndex(where: {
                POIKey(poi: $0) == key
                    && RoutePolyline.distanceMeters($0.location, poi.location) <= POIKey.matchRadiusMeters
            }) {
                let existing = result[index]
                if richness(poi) > richness(existing) {
                    // Keep the richer record but union the tags so visibility hints are not lost.
                    result[index] = poi.withTags(poi.tags.union(existing.tags))
                } else {
                    result[index] = existing.withTags(existing.tags.union(poi.tags))
                }
            } else {
                result.append(poi)
            }
        }
        return result
    }

    /// Rough "how worth mentioning" score used to break ties.
    public static func notability(_ poi: POI) -> Double {
        var score: Double
        switch poi.category {
        case .scenic, .historicSite, .attraction, .museum, .waterfall, .lake, .beach: score = 3
        case .park, .hiking, .entertainment: score = 2
        case .restaurant, .cafe, .shopping, .hotel: score = 1
        case .evCharger: score = 0
        }
        let lowerTags = Set(poi.tags.map { $0.lowercased() })
        if !lowerTags.isDisjoint(with: ["landmark", "bridge", "mountain", "castle", "lighthouse", "monument", "tower"]) {
            score += 2
        }
        if poi.tags.contains(where: { $0.hasPrefix("wikipedia:") }) { score += 1 }
        if let rating = poi.rating { score += min(Double(rating.totalRatings) / 1000, 1) }
        return score
    }

    private static func richness(_ poi: POI) -> Int {
        var score = 0
        if poi.description?.isEmpty == false { score += 1 }
        if poi.tags.contains(where: { $0.hasPrefix("wikipedia:") }) { score += 2 }
        if poi.rating != nil { score += 1 }
        return score
    }
}

extension POI {
    /// Copy of this POI with different tags.
    public func withTags(_ tags: Set<String>) -> POI {
        POI(
            id: id,
            name: name,
            description: description,
            fullDescription: fullDescription,
            category: category,
            location: location,
            contact: contact,
            hours: hours,
            rating: rating,
            source: source,
            tags: tags,
            createdAt: createdAt,
            updatedAt: updatedAt,
            distance: distance,
            images: images
        )
    }

    /// Wikipedia article title, when this POI came from (or was matched to) Wikipedia.
    public var wikipediaTitle: String? {
        tags.first(where: { $0.hasPrefix("wikipedia:") }).map { String($0.dropFirst("wikipedia:".count)) }
    }
}
