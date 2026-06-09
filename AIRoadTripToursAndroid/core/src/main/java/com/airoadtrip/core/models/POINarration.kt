package com.airoadtrip.core.models

import java.util.Date
import java.util.UUID

/**
 * Cached narration for a POI with usage tracking and regeneration logic.
 *
 * Narrations are reused until one of these conditions is met:
 * - Used 10+ times
 * - User-contributed facts have 10+ upvotes
 * - Last regenerated over 24 hours ago
 * - User reported inaccuracy
 */
data class POINarration(
    val id: String = UUID.randomUUID().toString(),
    val poiId: String, // Reference to POI
    val poiName: String,

    // Narration content
    val summaryText: String, // Brief summary (10-15 seconds spoken)
    val detailText: String, // Full narration (2-5 minutes spoken)
    val summaryAudioURL: String? = null, // Cached audio file path
    val detailAudioURL: String? = null, // Cached audio file path

    // Metadata
    val generatedAt: Date = Date(),
    val lastUsedAt: Date = Date(),
    val usageCount: Int = 0, // How many times this narration has been used
    val lastRegeneratedAt: Date = Date(),

    // User feedback
    val inaccuracyReports: Int = 0, // Number of users who reported inaccuracy
    val userRating: Double? = null, // Average user rating (1-5 stars)

    // Version tracking
    val version: Int = 1, // Increments each regeneration

    // Flags
    val includesUnverifiedFacts: Boolean = false, // If narration includes facts with <10 upvotes

    // Cost tracking (in USD)
    val summaryCost: Double = 0.0, // Cost to generate summary
    val detailCost: Double = 0.0, // Cost to generate detailed narration
    val modelUsed: String? = null, // AI model name (e.g., "grok-beta", "grok-2-latest")

    // Token usage
    val summaryInputTokens: Int = 0,
    val summaryOutputTokens: Int = 0,
    val detailInputTokens: Int = 0,
    val detailOutputTokens: Int = 0,

    // Performance tracking
    val generationDurationSeconds: Double = 0.0 // Total time to generate both narrations
) {
    /**
     * Total cost for this narration (summary + detail).
     */
    val totalCost: Double
        get() = summaryCost + detailCost

    /**
     * Total tokens used (input + output for both summary and detail).
     */
    val totalTokens: Int
        get() = summaryInputTokens + summaryOutputTokens + detailInputTokens + detailOutputTokens

    /**
     * Cost per token in dollars.
     */
    val costPerToken: Double
        get() = if (totalTokens > 0) totalCost / totalTokens else 0.0
    /**
     * Determines if narration should be regenerated based on usage and feedback.
     */
    fun shouldRegenerate(
        verifiedFactsCount: Int,
        unverifiedFactsCount: Int,
        userWantsUnverified: Boolean
    ): Boolean {
        // Always regenerate if user reported inaccuracy
        if (inaccuracyReports > 0) {
            return true
        }

        // Check if enough time has passed (24 hours)
        val hoursSinceRegeneration = (Date().time - lastRegeneratedAt.time) / (1000 * 60 * 60)
        val hasBeenUsed10Times = usageCount >= 10
        val hasVerifiedFacts = verifiedFactsCount > 0

        // Regenerate if:
        // 1. Used 10+ times AND has verified facts to include
        // 2. Last regenerated over 24 hours ago AND (used 10+ times OR has verified facts)
        if (hasBeenUsed10Times && hasVerifiedFacts) {
            return true
        }

        if (hoursSinceRegeneration >= 24 && (hasBeenUsed10Times || hasVerifiedFacts)) {
            return true
        }

        // Regenerate if user wants unverified facts and there are new ones available
        if (userWantsUnverified && unverifiedFactsCount > 0 && !includesUnverifiedFacts) {
            return true
        }

        return false
    }

    /**
     * Increments usage count and updates last used timestamp.
     */
    fun recordUsage(): POINarration {
        return copy(
            usageCount = usageCount + 1,
            lastUsedAt = Date()
        )
    }

    /**
     * Marks narration for regeneration by incrementing version.
     */
    fun markForRegeneration(): POINarration {
        return copy(
            version = version + 1,
            lastRegeneratedAt = Date(),
            usageCount = 0,
            inaccuracyReports = 0
        )
    }
}
