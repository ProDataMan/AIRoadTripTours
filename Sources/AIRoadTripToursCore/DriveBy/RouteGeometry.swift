import Foundation

/// Which side of the road a point of interest is on, relative to the direction of travel.
public enum RoadSide: String, Codable, Sendable, Hashable {
    case left
    case right
    /// Directly on the road (a bridge or tunnel you drive through, for example).
    case ahead

    /// Phrase used in spoken narration.
    public var spokenDirection: String {
        switch self {
        case .left: return "to your left"
        case .right: return "to your right"
        case .ahead: return "right ahead of you"
        }
    }
}

/// Where a location sits relative to a route.
public struct RouteProjection: Sendable, Equatable {
    /// Distance in meters from the start of the route to the closest point on the route.
    public let alongRouteMeters: Double
    /// Perpendicular distance in meters from the route to the location.
    public let offsetMeters: Double
    /// Side of the road, relative to the direction of travel.
    public let side: RoadSide
    /// Index of the route segment (points[i] → points[i+1]) that is closest.
    public let segmentIndex: Int
    /// Direction of travel on that segment, in degrees clockwise from north.
    public let routeBearingDegrees: Double
}

/// A driving route as an ordered list of coordinates, with distance helpers.
///
/// All math uses a local flat-earth (equirectangular) approximation per segment,
/// which is accurate to well under 1% for the short segments in a driving route.
public struct RoutePolyline: Codable, Sendable {
    public let points: [GeoLocation]
    /// `cumulativeMeters[i]` is the distance along the route to `points[i]`.
    public let cumulativeMeters: [Double]

    /// Below this offset a location counts as on the road itself (`RoadSide.ahead`).
    public static let onRoadThresholdMeters: Double = 25

    public init(points: [GeoLocation]) {
        // Drop consecutive duplicates so every segment has a direction.
        var cleaned: [GeoLocation] = []
        for point in points {
            if let last = cleaned.last,
               Self.distanceMeters(last, point) < 0.5 {
                continue
            }
            cleaned.append(point)
        }
        self.points = cleaned

        var cumulative: [Double] = []
        cumulative.reserveCapacity(cleaned.count)
        var total = 0.0
        for (index, point) in cleaned.enumerated() {
            if index > 0 {
                total += Self.distanceMeters(cleaned[index - 1], point)
            }
            cumulative.append(total)
        }
        self.cumulativeMeters = cumulative
    }

    /// Total length of the route in meters.
    public var totalMeters: Double { cumulativeMeters.last ?? 0 }

    /// Projects a location onto the route.
    ///
    /// - Parameters:
    ///   - location: The location to project.
    ///   - hint: Segment index to search around (use the previous result when tracking a moving car,
    ///     so a route that doubles back does not snap to the wrong leg). `nil` searches the whole route.
    ///   - window: Number of segments to search on each side of `hint`.
    /// - Returns: The projection, or `nil` when the route has fewer than two points.
    public func project(_ location: GeoLocation, hint: Int? = nil, window: Int = 150) -> RouteProjection? {
        guard points.count >= 2 else { return nil }
        let lastSegment = points.count - 2

        let range: ClosedRange<Int>
        if let hint {
            let center = min(max(hint, 0), lastSegment)
            range = max(0, center - window)...min(lastSegment, center + window)
        } else {
            range = 0...lastSegment
        }

        var best: (distance: Double, along: Double, cross: Double, index: Int, bearing: Double)?

        for index in range {
            let a = points[index]
            let b = points[index + 1]
            let (bx, by) = Self.localXY(of: b, relativeTo: a)
            let (px, py) = Self.localXY(of: location, relativeTo: a)
            let lengthSquared = bx * bx + by * by
            guard lengthSquared > 0 else { continue }

            let t = min(max((px * bx + py * by) / lengthSquared, 0), 1)
            let cx = t * bx
            let cy = t * by
            let distance = ((px - cx) * (px - cx) + (py - cy) * (py - cy)).squareRoot()

            if best == nil || distance < best!.distance {
                let segmentLength = lengthSquared.squareRoot()
                // z-component of (segment × point): positive means the point is to the left.
                let cross = bx * py - by * px
                let bearing = (atan2(bx, by) * 180 / .pi + 360).truncatingRemainder(dividingBy: 360)
                best = (distance, cumulativeMeters[index] + t * segmentLength, cross, index, bearing)
            }
        }

        guard let best else { return nil }

        let side: RoadSide
        if best.distance < Self.onRoadThresholdMeters {
            side = .ahead
        } else {
            side = best.cross > 0 ? .left : .right
        }

        return RouteProjection(
            alongRouteMeters: best.along,
            offsetMeters: best.distance,
            side: side,
            segmentIndex: best.index,
            routeBearingDegrees: best.bearing
        )
    }

    /// The location at a given distance along the route (clamped to the ends).
    public func location(atMeters meters: Double) -> GeoLocation? {
        guard let first = points.first, let last = points.last else { return nil }
        if meters <= 0 { return first }
        if meters >= totalMeters { return last }

        // Binary search for the segment that contains `meters`.
        var low = 0
        var high = cumulativeMeters.count - 1
        while high - low > 1 {
            let mid = (low + high) / 2
            if cumulativeMeters[mid] <= meters { low = mid } else { high = mid }
        }

        let a = points[low]
        let b = points[high]
        let segmentLength = cumulativeMeters[high] - cumulativeMeters[low]
        guard segmentLength > 0 else { return a }
        let t = (meters - cumulativeMeters[low]) / segmentLength
        return GeoLocation(
            latitude: a.latitude + (b.latitude - a.latitude) * t,
            longitude: a.longitude + (b.longitude - a.longitude) * t
        )
    }

    /// Evenly spaced locations along the route, always including the start and the end.
    public func sample(everyMeters spacing: Double) -> [GeoLocation] {
        guard spacing > 0, totalMeters > 0 else { return points }
        var samples: [GeoLocation] = []
        var distance = 0.0
        while distance < totalMeters {
            if let location = location(atMeters: distance) { samples.append(location) }
            distance += spacing
        }
        if let last = points.last { samples.append(last) }
        return samples
    }

    // MARK: - Geodesy helpers

    static let earthRadiusMeters = 6_371_008.8

    /// Great-circle distance in meters.
    public static func distanceMeters(_ a: GeoLocation, _ b: GeoLocation) -> Double {
        let lat1 = a.latitude * .pi / 180
        let lat2 = b.latitude * .pi / 180
        let dLat = lat2 - lat1
        let dLon = (b.longitude - a.longitude) * .pi / 180
        let h = sin(dLat / 2) * sin(dLat / 2) + cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * earthRadiusMeters * asin(min(1, h.squareRoot()))
    }

    /// East (x) and north (y) offset in meters of `point` from `origin`.
    static func localXY(of point: GeoLocation, relativeTo origin: GeoLocation) -> (Double, Double) {
        let latRad = origin.latitude * .pi / 180
        let x = (point.longitude - origin.longitude) * .pi / 180 * cos(latRad) * earthRadiusMeters
        let y = (point.latitude - origin.latitude) * .pi / 180 * earthRadiusMeters
        return (x, y)
    }
}
