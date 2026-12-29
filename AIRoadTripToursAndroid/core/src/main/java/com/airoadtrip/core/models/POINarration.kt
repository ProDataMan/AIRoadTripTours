package com.airoadtrip.core.models

import java.util.Date
import java.util.UUID

/**
 * Cached narration for a POI with usage tracking and regeneration logic.
 *
 * A narration is generated once and reused across tours and users. It is regenerated
 * only when there is a reason to believe the text would change:
 * - A user reported it as inaccurate
 * - New verified community facts exist that this version does not include (max once a day)
 * - The user wants unverified facts and new ones exist (max once a day)
 *
 * Usage count alone never triggers regeneration - popular narrations are the ones
 * whose reuse saves the most money.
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
    val generationDurationSeconds: Double = 0.0, // Total time to generate both narrations

    // Number of verified community facts folded into this version
    val verifiedFactsIncluded: Int = 0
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
     * Determines if narration should be regenerated based on feedback and new facts.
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

        val hoursSinceRegeneration = (Date().time - lastRegeneratedAt.time) / (1000 * 60 * 60)
        if (hoursSinceRegeneration < MIN_HOURS_BETWEEN_REGENERATIONS) {
            return false
        }

        // New verified facts this version doesn't include yet
        if (verifiedFactsCount > verifiedFactsIncluded) {
            return true
        }

        // User wants unverified facts and there are some this version doesn't include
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

    companion object {
        /** Minimum gap between regenerations of the same POI narration. */
        const val MIN_HOURS_BETWEEN_REGENERATIONS = 24L
    }
}
