import Foundation

/// Repository for managing POI narrations, user-contributed facts, and voting.
///
/// Handles caching, regeneration decisions, and community fact moderation.
public protocol NarrationRepository: Sendable {
    // MARK: - Narration Management

    /// Retrieves cached narration for a POI, or generates a new one if needed.
    func getNarration(
        for poi: POI,
        userWantsUnverifiedFacts: Bool,
        context: NarrationContext
    ) async throws -> POINarration

    /// Saves a generated narration to cache.
    func saveNarration(_ narration: POINarration) async throws

    /// Records usage of a narration (increments usage count).
    func recordNarrationUsage(narrationId: UUID) async throws

    /// Reports a narration as inaccurate.
    func reportNarrationInaccuracy(narrationId: UUID, userId: String, reason: String) async throws

    /// Rates a narration (1-5 stars).
    func rateNarration(narrationId: UUID, userId: String, rating: Int) async throws

    // MARK: - User-Contributed Facts

    /// Retrieves all facts for a POI.
    func getFacts(for poiId: UUID, includeUnverified: Bool) async throws -> [UserContributedFact]

    /// Retrieves verified facts (10+ upvotes) for a POI.
    func getVerifiedFacts(for poiId: UUID) async throws -> [UserContributedFact]

    /// Submits a new user-contributed fact.
    func submitFact(_ fact: UserContributedFact) async throws

    /// Updates an existing fact (for moderation or vote updates).
    func updateFact(_ fact: UserContributedFact) async throws

    /// Deletes a fact (by contributor or moderator).
    func deleteFact(id: UUID) async throws

    // MARK: - Voting

    /// Records a vote on a fact.
    func vote(on factId: UUID, userId: String, voteType: VoteType) async throws

    /// Removes a user's vote on a fact.
    func removeVote(on factId: UUID, userId: String) async throws

    /// Gets user's vote on a fact (if any).
    func getUserVote(on factId: UUID, userId: String) async throws -> FactVote?

    // MARK: - Statistics

    /// Gets stats for narration regeneration decision.
    func getNarrationStats(for poiId: UUID) async throws -> NarrationStats
}

/// Context for narration generation.
public struct NarrationContext: Sendable {
    public let previousPOIs: [POI]
    public let userInterests: Set<UserInterest>
    public let distanceFromPrevious: Double?
    public let sequenceNumber: Int

    public init(
        previousPOIs: [POI] = [],
        userInterests: Set<UserInterest> = [],
        distanceFromPrevious: Double? = nil,
        sequenceNumber: Int = 1
    ) {
        self.previousPOIs = previousPOIs
        self.userInterests = userInterests
        self.distanceFromPrevious = distanceFromPrevious
        self.sequenceNumber = sequenceNumber
    }
}

/// Statistics for narration regeneration decisions.
public struct NarrationStats: Sendable {
    public let currentNarration: POINarration?
    public let verifiedFactsCount: Int
    public let unverifiedFactsCount: Int
    public let totalFacts: Int
    public let averageFactScore: Double

    public init(
        currentNarration: POINarration?,
        verifiedFactsCount: Int,
        unverifiedFactsCount: Int,
        totalFacts: Int,
        averageFactScore: Double
    ) {
        self.currentNarration = currentNarration
        self.verifiedFactsCount = verifiedFactsCount
        self.unverifiedFactsCount = unverifiedFactsCount
        self.totalFacts = totalFacts
        self.averageFactScore = averageFactScore
    }

    /// Determines if narration should be regenerated.
    public func shouldRegenerate(userWantsUnverified: Bool) -> Bool {
        guard let narration = currentNarration else { return true }
        return narration.shouldRegenerate(
            verifiedFactsCount: verifiedFactsCount,
            unverifiedFactsCount: unverifiedFactsCount,
            userWantsUnverified: userWantsUnverified
        )
    }
}
