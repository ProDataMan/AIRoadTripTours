import Foundation
import AIRoadTripToursCore

/// Service that manages narration caching and generation with community facts.
///
/// Handles the logic for:
/// - Checking if cached narration exists
/// - Determining if regeneration is needed
/// - Including verified community facts
/// - Optionally including unverified facts
@available(iOS 17.0, macOS 14.0, *)
public actor CachedNarrationService {
    private let xaiService: XAIService
    private let narrationRepository: NarrationRepository
    private let userPreferences: UserPreferences

    public struct UserPreferences: Sendable {
        public let includeUnverifiedFacts: Bool
        public let userId: String

        public init(includeUnverifiedFacts: Bool, userId: String) {
            self.includeUnverifiedFacts = includeUnverifiedFacts
            self.userId = userId
        }
    }

    public init(
        xaiService: XAIService = XAIService(),
        narrationRepository: NarrationRepository,
        userPreferences: UserPreferences
    ) {
        self.xaiService = xaiService
        self.narrationRepository = narrationRepository
        self.userPreferences = userPreferences
    }

    // MARK: - Public Methods

    /// Gets or generates narration for a POI with caching logic.
    public func getNarration(
        for poi: POI,
        context: NarrationContext
    ) async throws -> POINarration {
        // Get narration stats to determine if regeneration is needed
        let stats = try await narrationRepository.getNarrationStats(for: poi.id)

        // Check if we should use cached narration or regenerate
        if let cached = stats.currentNarration,
           !stats.shouldRegenerate(userWantsUnverified: userPreferences.includeUnverifiedFacts) {
            print("✅ Using cached narration for \(poi.name) (version \(cached.version), used \(cached.usageCount) times)")

            // Record usage
            try await narrationRepository.recordNarrationUsage(narrationId: cached.id)

            return cached
        }

        // Generate new narration
        print("🔄 Generating new narration for \(poi.name)...")
        let newNarration = try await generateNarration(
            for: poi,
            context: context,
            stats: stats
        )

        // Save to cache
        try await narrationRepository.saveNarration(newNarration)

        return newNarration
    }

    /// Generates a tour summary narration for selected POIs.
    public func generateTourSummaryNarration(
        for pois: [POI],
        tourName: String?,
        userInterests: Set<UserInterest>
    ) async throws {
        print("📝 Generating tour summary narration for \(pois.count) POI(s)...")

        // Generate summary for each POI and cache it
        for (index, poi) in pois.enumerated() {
            let context = NarrationContext(
                previousPOIs: index > 0 ? Array(pois[0..<index]) : [],
                userInterests: userInterests,
                distanceFromPrevious: index > 0 ? pois[index - 1].location.distance(to: poi.location) : nil,
                sequenceNumber: index + 1
            )

            do {
                // Check if we have a cached summary
                let stats = try await narrationRepository.getNarrationStats(for: poi.id)
                if let cached = stats.currentNarration,
                   !cached.summaryText.isEmpty,
                   !stats.shouldRegenerate(userWantsUnverified: userPreferences.includeUnverifiedFacts) {
                    print("✅ Using cached summary for \(poi.name)")
                    continue
                }

                // Generate new summary
                let summaryText = try await xaiService.generatePOISummary(
                    for: poi,
                    distanceFromPrevious: context.distanceFromPrevious,
                    distanceFromStart: nil,
                    sequenceNumber: context.sequenceNumber
                )

                // Save summary narration
                let narration = POINarration(
                    poiId: poi.id,
                    poiName: poi.name,
                    summaryText: summaryText,
                    detailText: "" // Will be generated later if needed
                )

                try await narrationRepository.saveNarration(narration)
                print("✅ Summary narration saved for \(poi.name)")

            } catch {
                print("❌ Failed to generate summary for \(poi.name): \(error)")
            }
        }
    }

    // MARK: - Private Methods

    /// Generates a new narration including community facts.
    private func generateNarration(
        for poi: POI,
        context: NarrationContext,
        stats: NarrationStats
    ) async throws -> POINarration {
        // Get verified facts (always included)
        let verifiedFacts = try await narrationRepository.getVerifiedFacts(for: poi.id)

        // Get unverified facts if user wants them
        var unverifiedFacts: [UserContributedFact] = []
        if userPreferences.includeUnverifiedFacts {
            let allFacts = try await narrationRepository.getFacts(for: poi.id, includeUnverified: true)
            unverifiedFacts = allFacts.filter { !$0.isVerified }
        }

        // Build narration prompt with community facts
        let factsContext = buildFactsContext(verified: verifiedFacts, unverified: unverifiedFacts)

        // Generate summary
        let summaryText = try await xaiService.generatePOISummary(
            for: poi,
            distanceFromPrevious: context.distanceFromPrevious,
            distanceFromStart: nil,
            sequenceNumber: context.sequenceNumber
        )

        // Generate detailed narration with community facts
        let detailPrompt = buildDetailPromptWithFacts(poi: poi, context: context, factsContext: factsContext)
        let detailText = try await generateDetailWithFacts(prompt: detailPrompt)

        // Create narration record
        let version = (stats.currentNarration?.version ?? 0) + 1
        return POINarration(
            poiId: poi.id,
            poiName: poi.name,
            summaryText: summaryText,
            detailText: detailText,
            version: version,
            includesUnverifiedFacts: !unverifiedFacts.isEmpty
        )
    }

    /// Builds context string from community facts.
    private func buildFactsContext(
        verified: [UserContributedFact],
        unverified: [UserContributedFact]
    ) -> String {
        var context = ""

        if !verified.isEmpty {
            context += "\n\nVerified Community Facts (10+ upvotes):\n"
            for (index, fact) in verified.sorted(by: { $0.score > $1.score }).enumerated() {
                context += "\(index + 1). \(fact.factText)"
                if let source = fact.source {
                    context += " (Source: \(source))"
                }
                context += " [Score: \(fact.score)]\n"
            }
        }

        if !unverified.isEmpty {
            context += "\n\nRecent Community Contributions (not yet verified):\n"
            for (index, fact) in unverified.sorted(by: { $0.score > $1.score }).prefix(5).enumerated() {
                context += "\(index + 1). \(fact.factText)"
                if let source = fact.source {
                    context += " (Source: \(source))"
                }
                context += "\n"
            }
        }

        return context
    }

    /// Builds narration prompt including community facts.
    private func buildDetailPromptWithFacts(
        poi: POI,
        context: NarrationContext,
        factsContext: String
    ) -> String {
        var prompt = "Generate a detailed, engaging narration for \(poi.name)."

        if let description = poi.description {
            prompt += "\n\nDescription: \(description)"
        }

        prompt += "\n\nCategory: \(poi.category.rawValue)"

        if !context.userInterests.isEmpty {
            let interests = context.userInterests.map { $0.name }.joined(separator: ", ")
            prompt += "\n\nUser interests: \(interests)"
        }

        if !factsContext.isEmpty {
            prompt += "\n\nPlease incorporate these community-contributed facts:"
            prompt += factsContext
        }

        prompt += "\n\nCreate a 2-5 minute narration that is informative, engaging, and includes the verified community facts naturally within the narrative. For unverified facts, mention them as \"some visitors have noted\" or \"according to recent reports\" to indicate they are not yet fully verified."

        return prompt
    }

    /// Generates detail narration using AI service.
    private func generateDetailWithFacts(prompt: String) async throws -> String {
        // Use XAI service to generate narration
        // This would call the XAI API with the custom prompt
        // For now, we'll use the standard POI narration method
        // In production, you'd want a custom method that accepts the full prompt
        return try await xaiService.generateCompletion(prompt: prompt, maxTokens: 1500)
    }
}
