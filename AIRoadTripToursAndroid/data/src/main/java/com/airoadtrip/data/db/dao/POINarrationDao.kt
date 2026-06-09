package com.airoadtrip.data.db.dao

import androidx.room.*
import com.airoadtrip.data.db.entity.POINarrationEntity

/**
 * DAO for POI narrations with cost tracking.
 */
@Dao
interface POINarrationDao {

    /**
     * Gets the current narration for a specific POI.
     */
    @Query("SELECT * FROM poi_narrations WHERE poi_id = :poiId ORDER BY version DESC LIMIT 1")
    suspend fun getNarrationForPOI(poiId: String): POINarrationEntity?

    /**
     * Gets all narrations ordered by generation date (newest first).
     */
    @Query("SELECT * FROM poi_narrations ORDER BY generated_at DESC")
    suspend fun getAllNarrations(): List<POINarrationEntity>

    /**
     * Gets all narrations within a date range.
     */
    @Query("""
        SELECT * FROM poi_narrations
        WHERE generated_at >= :startDate AND generated_at <= :endDate
        ORDER BY generated_at DESC
    """)
    suspend fun getNarrationsInRange(startDate: Long, endDate: Long): List<POINarrationEntity>

    /**
     * Gets the most recently used narrations.
     */
    @Query("SELECT * FROM poi_narrations ORDER BY last_used_at DESC LIMIT :limit")
    suspend fun getRecentlyUsedNarrations(limit: Int = 50): List<POINarrationEntity>

    /**
     * Gets narrations that need regeneration based on usage count.
     */
    @Query("SELECT * FROM poi_narrations WHERE usage_count >= 10")
    suspend fun getNarrationsNeedingRegeneration(): List<POINarrationEntity>

    /**
     * Gets narrations with inaccuracy reports.
     */
    @Query("SELECT * FROM poi_narrations WHERE inaccuracy_reports > 0 ORDER BY inaccuracy_reports DESC")
    suspend fun getNarrationsWithInaccuracies(): List<POINarrationEntity>

    /**
     * Inserts or replaces a narration.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(narration: POINarrationEntity)

    /**
     * Inserts multiple narrations.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(narrations: List<POINarrationEntity>)

    /**
     * Updates an existing narration.
     */
    @Update
    suspend fun update(narration: POINarrationEntity)

    /**
     * Deletes a specific narration.
     */
    @Delete
    suspend fun delete(narration: POINarrationEntity)

    /**
     * Increments the usage count and updates last used timestamp.
     */
    @Query("""
        UPDATE poi_narrations
        SET usage_count = usage_count + 1, last_used_at = :timestamp
        WHERE id = :id
    """)
    suspend fun incrementUsageCount(id: String, timestamp: Long)

    /**
     * Increments the inaccuracy report count.
     */
    @Query("UPDATE poi_narrations SET inaccuracy_reports = inaccuracy_reports + 1 WHERE id = :id")
    suspend fun incrementInaccuracyReports(id: String)

    /**
     * Updates the user rating.
     */
    @Query("UPDATE poi_narrations SET user_rating = :rating WHERE id = :id")
    suspend fun updateUserRating(id: String, rating: Double)

    // Cost analytics queries

    /**
     * Gets the total cost of all narrations.
     */
    @Query("SELECT COALESCE(SUM(summary_cost + detail_cost), 0.0) FROM poi_narrations")
    suspend fun getTotalCost(): Double

    /**
     * Gets the total cost within a date range.
     */
    @Query("""
        SELECT COALESCE(SUM(summary_cost + detail_cost), 0.0) FROM poi_narrations
        WHERE generated_at >= :startDate AND generated_at <= :endDate
    """)
    suspend fun getTotalCostInRange(startDate: Long, endDate: Long): Double

    /**
     * Gets the average cost per narration.
     */
    @Query("SELECT COALESCE(AVG(summary_cost + detail_cost), 0.0) FROM poi_narrations")
    suspend fun getAverageCost(): Double

    /**
     * Gets the total number of narrations.
     */
    @Query("SELECT COUNT(*) FROM poi_narrations")
    suspend fun getNarrationCount(): Int

    /**
     * Gets the total number of tokens used (input + output).
     */
    @Query("""
        SELECT COALESCE(SUM(
            summary_input_tokens + summary_output_tokens +
            detail_input_tokens + detail_output_tokens
        ), 0) FROM poi_narrations
    """)
    suspend fun getTotalTokens(): Int

    /**
     * Gets total tokens used within a date range.
     */
    @Query("""
        SELECT COALESCE(SUM(
            summary_input_tokens + summary_output_tokens +
            detail_input_tokens + detail_output_tokens
        ), 0) FROM poi_narrations
        WHERE generated_at >= :startDate AND generated_at <= :endDate
    """)
    suspend fun getTotalTokensInRange(startDate: Long, endDate: Long): Int

    /**
     * Gets cost breakdown by model.
     */
    @Query("""
        SELECT
            model_used,
            COUNT(*) as count,
            SUM(summary_cost + detail_cost) as total_cost,
            SUM(summary_input_tokens + summary_output_tokens + detail_input_tokens + detail_output_tokens) as total_tokens
        FROM poi_narrations
        WHERE model_used IS NOT NULL
        GROUP BY model_used
        ORDER BY total_cost DESC
    """)
    suspend fun getCostByModel(): List<ModelCostSummary>

    /**
     * Gets the most expensive narrations.
     */
    @Query("""
        SELECT * FROM poi_narrations
        ORDER BY (summary_cost + detail_cost) DESC
        LIMIT :limit
    """)
    suspend fun getMostExpensiveNarrations(limit: Int = 10): List<POINarrationEntity>

    /**
     * Deletes old narrations that haven't been used recently.
     * Keeps narrations used in the last 30 days or with high usage counts.
     */
    @Query("""
        DELETE FROM poi_narrations
        WHERE last_used_at < :cutoffTimestamp
        AND usage_count < 5
        AND inaccuracy_reports = 0
    """)
    suspend fun deleteOldUnusedNarrations(cutoffTimestamp: Long): Int
}

/**
 * Cost summary by AI model.
 */
data class ModelCostSummary(
    @ColumnInfo(name = "model_used")
    val modelUsed: String,

    @ColumnInfo(name = "count")
    val count: Int,

    @ColumnInfo(name = "total_cost")
    val totalCost: Double,

    @ColumnInfo(name = "total_tokens")
    val totalTokens: Int
)
