package com.airoadtrip.domain.repository

import com.airoadtrip.core.models.*
import com.airoadtrip.core.utils.Result

/**
 * Repository for managing POI narrations, user-contributed facts, and voting.
 *
 * Handles caching, regeneration decisions, and community fact moderation.
 */
interface NarrationRepository {
    // MARK: - Narration Management

    /**
     * Retrieves cached narration for a POI, or generates a new one if needed.
     */
    suspend fun getNarration(
        poi: POI,
        userWantsUnverifiedFacts: Boolean,
        context: NarrationContext
    ): Result<POINarration>

    /**
     * Saves a generated narration to cache.
     */
    suspend fun saveNarration(narration: POINarration): Result<Unit>

    /**
     * Records usage of a narration (increments usage count).
     */
    suspend fun recordNarrationUsage(narrationId: String): Result<Unit>

    /**
     * Reports a narration as inaccurate.
     */
    suspend fun reportNarrationInaccuracy(
        narrationId: String,
        userId: String,
        reason: String
    ): Result<Unit>

    /**
     * Rates a narration (1-5 stars).
     */
    suspend fun rateNarration(
        narrationId: String,
        userId: String,
        rating: Int
    ): Result<Unit>

    // MARK: - User-Contributed Facts

    /**
     * Retrieves all facts for a POI.
     */
    suspend fun getFacts(poiId: String, includeUnverified: Boolean): Result<List<UserContributedFact>>

    /**
     * Retrieves verified facts (10+ upvotes) for a POI.
     */
    suspend fun getVerifiedFacts(poiId: String): Result<List<UserContributedFact>>

    /**
     * Submits a new user-contributed fact.
     */
    suspend fun submitFact(fact: UserContributedFact): Result<Unit>

    /**
     * Updates an existing fact (for moderation or vote updates).
     */
    suspend fun updateFact(fact: UserContributedFact): Result<Unit>

    /**
     * Deletes a fact (by contributor or moderator).
     */
    suspend fun deleteFact(id: String): Result<Unit>

    // MARK: - Voting

    /**
     * Records a vote on a fact.
     */
    suspend fun vote(factId: String, userId: String, voteType: VoteType): Result<Unit>

    /**
     * Removes a user's vote on a fact.
     */
    suspend fun removeVote(factId: String, userId: String): Result<Unit>

    /**
     * Gets user's vote on a fact (if any).
     */
    suspend fun getUserVote(factId: String, userId: String): Result<FactVote?>

    // MARK: - Statistics

    /**
     * Gets stats for narration regeneration decision.
     */
    suspend fun getNarrationStats(poiId: String): Result<NarrationStats>
}

/**
 * Context for narration generation.
 */
data class NarrationContext(
    val previousPOIs: List<POI> = emptyList(),
    val userInterests: List<String> = emptyList(),
    val distanceFromPrevious: Double? = null,
    val sequenceNumber: Int = 1
)

/**
 * Statistics for narration regeneration decisions.
 */
data class NarrationStats(
    val currentNarration: POINarration?,
    val verifiedFactsCount: Int,
    val unverifiedFactsCount: Int,
    val totalFacts: Int,
    val averageFactScore: Double
) {
    /**
     * Determines if narration should be regenerated.
     */
    fun shouldRegenerate(userWantsUnverified: Boolean): Boolean {
        return currentNarration?.shouldRegenerate(
            verifiedFactsCount,
            unverifiedFactsCount,
            userWantsUnverified
        ) ?: true
    }
}
