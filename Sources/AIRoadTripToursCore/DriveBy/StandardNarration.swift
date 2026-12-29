import Foundation

/// The reusable "story" of a place: the same no matter which direction you come from,
/// what you saw before or what comes next.
///
/// It is written once, saved and replayed on every later trip past the same place. The
/// trip-specific intro and outro are composed around it at drive time by `DriveByNarrationComposer`.
public struct StandardPOINarration: Identifiable, Codable, Sendable, Hashable {
    public enum Source: String, Codable, Sendable {
        /// Written by an AI model, grounded on Wikipedia where available.
        case ai
        /// Taken from the Wikipedia article introduction.
        case wikipedia
        /// Built from whatever description the POI had. Worth replacing when a better source is available.
        case basic
    }

    public let id: UUID
    public let key: POIKey
    public let poiName: String
    public let location: GeoLocation
    public let category: POICategory
    public let text: String
    public let source: Source
    public let model: String?
    public let createdAt: Date
    public var usageCount: Int
    public var lastUsedAt: Date?

    public init(
        id: UUID = UUID(),
        poi: POI,
        text: String,
        source: Source,
        model: String? = nil,
        createdAt: Date = Date(),
        usageCount: Int = 0,
        lastUsedAt: Date? = nil
    ) {
        self.id = id
        self.key = POIKey(poi: poi)
        self.poiName = poi.name
        self.location = poi.location
        self.category = poi.category
        self.text = text
        self.source = source
        self.model = model
        self.createdAt = createdAt
        self.usageCount = usageCount
        self.lastUsedAt = lastUsedAt
    }

    /// True when this narration belongs to `poi` (same normalized name, close enough).
    public func matches(_ poi: POI) -> Bool {
        key == POIKey(poi: poi)
            && RoutePolyline.distanceMeters(location, poi.location) <= POIKey.matchRadiusMeters
    }
}

/// Persistence for standard narrations.
public protocol StandardNarrationStore: Sendable {
    func narration(for poi: POI) async -> StandardPOINarration?
    func save(_ narration: StandardPOINarration) async throws
    func recordUse(of id: UUID) async
    func all() async -> [StandardPOINarration]
}

/// Keeps standard narrations in memory. Useful for tests and previews.
public actor InMemoryStandardNarrationStore: StandardNarrationStore {
    private var items: [StandardPOINarration] = []

    public init(_ items: [StandardPOINarration] = []) { self.items = items }

    public func narration(for poi: POI) -> StandardPOINarration? {
        items.first { $0.matches(poi) }
    }

    public func save(_ narration: StandardPOINarration) {
        items.removeAll { $0.key == narration.key && RoutePolyline.distanceMeters($0.location, narration.location) <= POIKey.matchRadiusMeters }
        items.append(narration)
    }

    public func recordUse(of id: UUID) {
        guard let index = items.firstIndex(where: { $0.id == id }) else { return }
        items[index].usageCount += 1
        items[index].lastUsedAt = Date()
    }

    public func all() -> [StandardPOINarration] { items }
}

/// Saves standard narrations as one JSON file on the device (Application Support by default).
///
/// This is the on-device cache. When a backend exists, the same records can be uploaded so that
/// every user shares them and a place's story is only ever written once.
public actor FileStandardNarrationStore: StandardNarrationStore {
    private let fileURL: URL
    private var items: [StandardPOINarration]?

    public init(fileURL: URL? = nil) {
        if let fileURL {
            self.fileURL = fileURL
        } else {
            let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
                ?? FileManager.default.temporaryDirectory
            self.fileURL = base
                .appendingPathComponent("DriveBy", isDirectory: true)
                .appendingPathComponent("standard-narrations.json")
        }
    }

    public func narration(for poi: POI) -> StandardPOINarration? {
        loaded().first { $0.matches(poi) }
    }

    public func save(_ narration: StandardPOINarration) throws {
        var current = loaded()
        current.removeAll { $0.key == narration.key && RoutePolyline.distanceMeters($0.location, narration.location) <= POIKey.matchRadiusMeters }
        current.append(narration)
        items = current
        try persist()
    }

    public func recordUse(of id: UUID) {
        var current = loaded()
        guard let index = current.firstIndex(where: { $0.id == id }) else { return }
        current[index].usageCount += 1
        current[index].lastUsedAt = Date()
        items = current
        try? persist()
    }

    public func all() -> [StandardPOINarration] { loaded() }

    private func loaded() -> [StandardPOINarration] {
        if let items { return items }
        let decoded: [StandardPOINarration]
        if let data = try? Data(contentsOf: fileURL),
           let values = try? JSONDecoder().decode([StandardPOINarration].self, from: data) {
            decoded = values
        } else {
            decoded = []
        }
        items = decoded
        return decoded
    }

    private func persist() throws {
        try FileManager.default.createDirectory(
            at: fileURL.deletingLastPathComponent(),
            withIntermediateDirectories: true
        )
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        let data = try encoder.encode(items ?? [])
        try data.write(to: fileURL, options: .atomic)
    }
}
