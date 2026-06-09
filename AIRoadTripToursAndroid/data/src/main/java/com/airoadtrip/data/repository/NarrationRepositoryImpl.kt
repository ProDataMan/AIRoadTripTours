package com.airoadtrip.data.repository

import com.airoadtrip.core.models.*
import com.airoadtrip.core.utils.Result
import com.airoadtrip.data.db.dao.POINarrationDao
import com.airoadtrip.data.db.entity.POINarrationEntity
import com.airoadtrip.domain.model.ModelCostInfo
import com.airoadtrip.domain.repository.NarrationContext
import com.airoadtrip.domain.repository.NarrationRepository
import com.airoadtrip.domain.repository.NarrationStats
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of NarrationRepository using Room database.
 */
@Singleton
class NarrationRepositoryImpl @Inject constructor(
    private val narrationDao: POINarrationDao
) : NarrationRepository {

    // MARK: - Narration Management

    override suspend fun getNarration(
        poi: POI,
        userWantsUnverifiedFacts: Boolean,
        context: NarrationContext
    ): Result<POINarration> {
        return try {
            val entity = narrationDao.getNarrationForPOI(poi.id)
            if (entity != null) {
                Result.Success(entity.toDomain())
            } else {
                Result.Error(Exception("No narration found for POI: ${poi.id}"))
            }
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    override suspend fun saveNarration(narration: POINarration): Result<Unit> {
        return try {
            val entity = POINarrationEntity.fromDomain(narration)
            narrationDao.insert(entity)
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    override suspend fun recordNarrationUsage(narrationId: String): Result<Unit> {
        return try {
            narrationDao.incrementUsageCount(narrationId, System.currentTimeMillis())
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    override suspend fun reportNarrationInaccuracy(
        narrationId: String,
        userId: String,
        reason: String
    ): Result<Unit> {
        return try {
            narrationDao.incrementInaccuracyReports(narrationId)
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    override suspend fun rateNarration(
        narrationId: String,
        userId: String,
        rating: Int
    ): Result<Unit> {
        return try {
            // Convert 1-5 rating to 0.0-5.0 double
            narrationDao.updateUserRating(narrationId, rating.toDouble())
            Result.Success(Unit)
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    // MARK: - User-Contributed Facts (Stub implementations - database tables TBD)

    override suspend fun getFacts(
        poiId: String,
        includeUnverified: Boolean
    ): Result<List<UserContributedFact>> {
        // TODO: Implement when UserContributedFact table is added
        return Result.Success(emptyList())
    }

    override suspend fun getVerifiedFacts(poiId: String): Result<List<UserContributedFact>> {
        // TODO: Implement when UserContributedFact table is added
        return Result.Success(emptyList())
    }

    override suspend fun submitFact(fact: UserContributedFact): Result<Unit> {
        // TODO: Implement when UserContributedFact table is added
        return Result.Success(Unit)
    }

    override suspend fun updateFact(fact: UserContributedFact): Result<Unit> {
        // TODO: Implement when UserContributedFact table is added
        return Result.Success(Unit)
    }

    override suspend fun deleteFact(id: String): Result<Unit> {
        // TODO: Implement when UserContributedFact table is added
        return Result.Success(Unit)
    }

    // MARK: - Voting (Stub implementations - database tables TBD)

    override suspend fun vote(
        factId: String,
        userId: String,
        voteType: VoteType
    ): Result<Unit> {
        // TODO: Implement when FactVote table is added
        return Result.Success(Unit)
    }

    override suspend fun removeVote(factId: String, userId: String): Result<Unit> {
        // TODO: Implement when FactVote table is added
        return Result.Success(Unit)
    }

    override suspend fun getUserVote(factId: String, userId: String): Result<FactVote?> {
        // TODO: Implement when FactVote table is added
        return Result.Success(null)
    }

    // MARK: - Statistics

    override suspend fun getNarrationStats(poiId: String): Result<NarrationStats> {
        return try {
            val narration = narrationDao.getNarrationForPOI(poiId)?.toDomain()

            // TODO: Get actual fact counts from UserContributedFact table
            val verifiedFactsCount = 0
            val unverifiedFactsCount = 0

            Result.Success(
                NarrationStats(
                    currentNarration = narration,
                    verifiedFactsCount = verifiedFactsCount,
                    unverifiedFactsCount = unverifiedFactsCount,
                    totalFacts = verifiedFactsCount + unverifiedFactsCount,
                    averageFactScore = 0.0
                )
            )
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    // MARK: - Admin Analytics Methods

    /**
     * Gets all narrations for admin cost analytics.
     */
    suspend fun getAllNarrations(): Result<List<POINarration>> {
        return try {
            val entities = narrationDao.getAllNarrations()
            Result.Success(entities.map { it.toDomain() })
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    /**
     * Gets narrations within a date range for cost analytics.
     */
    suspend fun getNarrationsInRange(startDate: Long, endDate: Long): Result<List<POINarration>> {
        return try {
            val entities = narrationDao.getNarrationsInRange(startDate, endDate)
            Result.Success(entities.map { it.toDomain() })
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    /**
     * Gets cost summary for a period.
     */
    suspend fun getCostSummary(startDate: Long, endDate: Long): Result<CostSummary> {
        return try {
            val totalAICost = narrationDao.getTotalCostInRange(startDate, endDate)
            val totalTokens = narrationDao.getTotalTokensInRange(startDate, endDate)

            // TODO: Add Places API and Navigation costs from Tours when available
            Result.Success(
                CostSummary(
                    totalCost = totalAICost,
                    placesApiCost = 0.0, // TODO: Sum from Tour.pois.placesApiCost
                    geocodingCost = 0.0, // TODO: Sum from Tour.navigationCost
                    directionsCost = 0.0, // TODO: Sum from Tour.navigationCost
                    mapsCost = 0.0, // TODO: Sum from Tour.navigationCost
                    aiCost = totalAICost,
                    ttsCost = 0.0, // TODO: Track TTS costs
                    storageCost = 0.0, // TODO: Track storage costs
                    periodStart = startDate,
                    periodEnd = endDate
                )
            )
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    /**
     * Gets total cost of all narrations.
     */
    suspend fun getTotalCost(): Result<Double> {
        return try {
            val total = narrationDao.getTotalCost()
            Result.Success(total)
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    /**
     * Gets average cost per narration.
     */
    suspend fun getAverageCost(): Result<Double> {
        return try {
            val average = narrationDao.getAverageCost()
            Result.Success(average)
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    /**
     * Gets cost breakdown by AI model.
     */
    suspend fun getCostByModel(): Result<List<ModelCostInfo>> {
        return try {
            val summaries = narrationDao.getCostByModel()
            val modelCosts = summaries.map { summary ->
                ModelCostInfo(
                    modelName = summary.modelUsed,
                    narrationCount = summary.count,
                    totalCost = summary.totalCost,
                    totalTokens = summary.totalTokens,
                    averageCost = summary.totalCost / summary.count
                )
            }
            Result.Success(modelCosts)
        } catch (e: Exception) {
            Result.Error(e)
        }
    }

    /**
     * Gets the most expensive narrations for cost analysis.
     */
    suspend fun getMostExpensiveNarrations(limit: Int = 10): Result<List<POINarration>> {
        return try {
            val entities = narrationDao.getMostExpensiveNarrations(limit)
            Result.Success(entities.map { it.toDomain() })
        } catch (e: Exception) {
            Result.Error(e)
        }
    }
}
