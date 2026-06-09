import Foundation

/// Cached narration for a POI with usage tracking and regeneration logic.
///
/// Narrations are reused until one of these conditions is met:
/// - Used 10+ times
/// - User-contributed facts have 10+ upvotes
/// - Last regenerated over 24 hours ago
/// - User reported inaccuracy
public struct POINarration: Identifiable, Codable, Hashable, Sendable {
    public let id: UUID
    public let poiId: UUID // Reference to POI
    public let poiName: String

    // Narration content
    public let summaryText: String // Brief summary (10-15 seconds spoken)
    public let detailText: String // Full narration (2-5 minutes spoken)
    public var summaryAudioURL: URL? // Cached audio file path
    public var detailAudioURL: URL? // Cached audio file path

    // Metadata
    public let generatedAt: Date
    public var lastUsedAt: Date
    public var usageCount: Int // How many times this narration has been used
    public var lastRegeneratedAt: Date

    // User feedback
    public var inaccuracyReports: Int // Number of users who reported inaccuracy
    public var userRating: Double? // Average user rating (1-5 stars)

    // Version tracking
    public var version: Int // Increments each regeneration

    // Flags
    public var includesUnverifiedFacts: Bool // If narration includes facts with <10 upvotes

    // Cost tracking (in USD)
    public var summaryCost: Double // Cost to generate summary
    public var detailCost: Double // Cost to generate detailed narration
    public var modelUsed: String? // AI model name (e.g., "grok-beta", "grok-2-latest")

    // Token usage
    public var summaryInputTokens: Int
    public var summaryOutputTokens: Int
    public var detailInputTokens: Int
    public var detailOutputTokens: Int

    // Performance tracking
    public var generationDurationSeconds: TimeInterval // Total time to generate both narrations

    /// Total cost for this narration (summary + detail).
    public var totalCost: Double {
        summaryCost + detailCost
    }

    /// Total tokens used (input + output for both summary and detail).
    public var totalTokens: Int {
        summaryInputTokens + summaryOutputTokens + detailInputTokens + detailOutputTokens
    }

    /// Cost per token in dollars.
    public var costPerToken: Double {
        totalTokens > 0 ? totalCost / Double(totalTokens) : 0.0
    }

    public init(
        id: UUID = UUID(),
        poiId: UUID,
        poiName: String,
        summaryText: String,
        detailText: String,
        summaryAudioURL: URL? = nil,
        detailAudioURL: URL? = nil,
        generatedAt: Date = Date(),
        lastUsedAt: Date = Date(),
        usageCount: Int = 0,
        lastRegeneratedAt: Date = Date(),
        inaccuracyReports: Int = 0,
        userRating: Double? = nil,
        version: Int = 1,
        includesUnverifiedFacts: Bool = false,
        summaryCost: Double = 0.0,
        detailCost: Double = 0.0,
        modelUsed: String? = nil,
        summaryInputTokens: Int = 0,
        summaryOutputTokens: Int = 0,
        detailInputTokens: Int = 0,
        detailOutputTokens: Int = 0,
        generationDurationSeconds: TimeInterval = 0.0
    ) {
        self.id = id
        self.poiId = poiId
        self.poiName = poiName
        self.summaryText = summaryText
        self.detailText = detailText
        self.summaryAudioURL = summaryAudioURL
        self.detailAudioURL = detailAudioURL
        self.generatedAt = generatedAt
        self.lastUsedAt = lastUsedAt
        self.usageCount = usageCount
        self.lastRegeneratedAt = lastRegeneratedAt
        self.inaccuracyReports = inaccuracyReports
        self.userRating = userRating
        self.version = version
        self.includesUnverifiedFacts = includesUnverifiedFacts
        self.summaryCost = summaryCost
        self.detailCost = detailCost
        self.modelUsed = modelUsed
        self.summaryInputTokens = summaryInputTokens
        self.summaryOutputTokens = summaryOutputTokens
        self.detailInputTokens = detailInputTokens
        self.detailOutputTokens = detailOutputTokens
        self.generationDurationSeconds = generationDurationSeconds
    }

    /// Determines if narration should be regenerated based on usage and feedback.
    public func shouldRegenerate(verifiedFactsCount: Int, unverifiedFactsCount: Int, userWantsUnverified: Bool) -> Bool {
        // Always regenerate if user reported inaccuracy
        if inaccuracyReports > 0 {
            return true
        }

        // Check if enough time has passed (24 hours)
        let hoursSinceRegeneration = Date().timeIntervalSince(lastRegeneratedAt) / 3600
        let hasBeenUsed10Times = usageCount >= 10
        let hasVerifiedFacts = verifiedFactsCount > 0

        // Regenerate if:
        // 1. Used 10+ times AND has verified facts to include
        // 2. Last regenerated over 24 hours ago AND (used 10+ times OR has verified facts)
        if hasBeenUsed10Times && hasVerifiedFacts {
            return true
        }

        if hoursSinceRegeneration >= 24 && (hasBeenUsed10Times || hasVerifiedFacts) {
            return true
        }

        // Regenerate if user wants unverified facts and there are new ones available
        if userWantsUnverified && unverifiedFactsCount > 0 && !includesUnverifiedFacts {
            return true
        }

        return false
    }

    /// Increments usage count and updates last used timestamp.
    public mutating func recordUsage() {
        usageCount += 1
        lastUsedAt = Date()
    }

    /// Marks narration for regeneration by incrementing version.
    public mutating func markForRegeneration() {
        version += 1
        lastRegeneratedAt = Date()
        usageCount = 0
        inaccuracyReports = 0
    }
}
