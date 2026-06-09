import Foundation

/// User-contributed interesting fact about a POI.
///
/// Facts require 10+ upvotes before being included in generated narrations.
/// Users can flag facts as inaccurate or spam.
public struct UserContributedFact: Identifiable, Codable, Hashable, Sendable {
    public let id: UUID
    public let poiId: UUID
    public let userId: String // User who contributed the fact
    public let userName: String // Display name of contributor

    public let factText: String
    public let source: String? // Optional source/citation
    public let createdAt: Date

    // Voting and verification
    public var upvotes: Int
    public var downvotes: Int
    public var isVerified: Bool // True if upvotes >= 10

    // Moderation
    public var inaccuracyFlags: Int // Number of users who flagged as inaccurate
    public var spamFlags: Int
    public var isHidden: Bool // Hidden if flagged too many times

    // Metadata
    public var category: FactCategory
    public var tags: [String]

    public init(
        id: UUID = UUID(),
        poiId: UUID,
        userId: String,
        userName: String,
        factText: String,
        source: String? = nil,
        createdAt: Date = Date(),
        upvotes: Int = 0,
        downvotes: Int = 0,
        isVerified: Bool = false,
        inaccuracyFlags: Int = 0,
        spamFlags: Int = 0,
        isHidden: Bool = false,
        category: FactCategory = .general,
        tags: [String] = []
    ) {
        self.id = id
        self.poiId = poiId
        self.userId = userId
        self.userName = userName
        self.factText = factText
        self.source = source
        self.createdAt = createdAt
        self.upvotes = upvotes
        self.downvotes = downvotes
        self.isVerified = isVerified
        self.inaccuracyFlags = inaccuracyFlags
        self.spamFlags = spamFlags
        self.isHidden = isHidden
        self.category = category
        self.tags = tags
    }

    /// Updates verification status based on upvote count.
    public mutating func updateVerificationStatus() {
        isVerified = upvotes >= 10
    }

    /// Checks if fact should be hidden due to flags.
    public mutating func updateHiddenStatus() {
        // Hide if 5+ inaccuracy flags or 3+ spam flags
        isHidden = inaccuracyFlags >= 5 || spamFlags >= 3
    }

    /// Net score (upvotes - downvotes).
    public var score: Int {
        upvotes - downvotes
    }
}

/// Category of user-contributed fact.
public enum FactCategory: String, Codable, CaseIterable, Sendable {
    case history = "History"
    case architecture = "Architecture"
    case culture = "Culture"
    case nature = "Nature"
    case trivia = "Trivia"
    case events = "Events"
    case general = "General"

    public var icon: String {
        switch self {
        case .history: return "book.fill"
        case .architecture: return "building.columns.fill"
        case .culture: return "theatermasks.fill"
        case .nature: return "leaf.fill"
        case .trivia: return "lightbulb.fill"
        case .events: return "calendar"
        case .general: return "info.circle.fill"
        }
    }
}
