package com.airoadtrip.data.db.dao

import androidx.room.*
import com.airoadtrip.data.db.entity.ApiResponseCacheEntity
import com.airoadtrip.data.db.entity.ApiUsageEventEntity
import com.airoadtrip.data.db.entity.TourRunEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO for the API usage ledger and its cost reports.
 *
 * All report queries take an inclusive [startDate, endDate] window in epoch millis;
 * pass 0 and Long.MAX_VALUE for all time.
 */
@Dao
interface ApiUsageDao {

    @Insert
    suspend fun insert(event: ApiUsageEventEntity)

    @Query("""
        SELECT * FROM api_usage_events
        WHERE timestamp BETWEEN :startDate AND :endDate
        ORDER BY timestamp DESC
    """)
    suspend fun getEventsInRange(startDate: Long, endDate: Long): List<ApiUsageEventEntity>

    @Query("""
        SELECT COALESCE(SUM(cost_usd), 0.0) FROM api_usage_events
        WHERE timestamp >= :since
    """)
    suspend fun getCostSince(since: Long): Double

    @Query("""
        SELECT COALESCE(SUM(cost_usd), 0.0) FROM api_usage_events
        WHERE timestamp >= :since AND service = :service
    """)
    suspend fun getCostSinceForService(since: Long, service: String): Double

    @Query("""
        SELECT service AS group_key,
            SUM(CASE WHEN cache_hit = 0 THEN request_count ELSE 0 END) AS calls,
            COALESCE(SUM(cost_usd), 0.0) AS cost_usd,
            SUM(CASE WHEN cache_hit = 1 THEN 1 ELSE 0 END) AS cache_hits,
            COALESCE(SUM(saved_usd), 0.0) AS saved_usd
        FROM api_usage_events
        WHERE timestamp BETWEEN :startDate AND :endDate
        GROUP BY service
        ORDER BY cost_usd DESC
    """)
    suspend fun getUsageByService(startDate: Long, endDate: Long): List<UsageAggregate>

    @Query("""
        SELECT operation AS group_key,
            SUM(CASE WHEN cache_hit = 0 THEN request_count ELSE 0 END) AS calls,
            COALESCE(SUM(cost_usd), 0.0) AS cost_usd,
            SUM(CASE WHEN cache_hit = 1 THEN 1 ELSE 0 END) AS cache_hits,
            COALESCE(SUM(saved_usd), 0.0) AS saved_usd
        FROM api_usage_events
        WHERE timestamp BETWEEN :startDate AND :endDate
        GROUP BY operation
        ORDER BY cost_usd DESC
    """)
    suspend fun getUsageByOperation(startDate: Long, endDate: Long): List<UsageAggregate>

    @Query("""
        SELECT poi_id AS group_key,
            SUM(CASE WHEN cache_hit = 0 THEN request_count ELSE 0 END) AS calls,
            COALESCE(SUM(cost_usd), 0.0) AS cost_usd,
            SUM(CASE WHEN cache_hit = 1 THEN 1 ELSE 0 END) AS cache_hits,
            COALESCE(SUM(saved_usd), 0.0) AS saved_usd
        FROM api_usage_events
        WHERE timestamp BETWEEN :startDate AND :endDate AND poi_id IS NOT NULL
        GROUP BY poi_id
        ORDER BY cost_usd DESC
        LIMIT :limit
    """)
    suspend fun getTopPois(startDate: Long, endDate: Long, limit: Int): List<UsageAggregate>

    @Query("""
        SELECT tour_run_id AS group_key,
            SUM(CASE WHEN cache_hit = 0 THEN request_count ELSE 0 END) AS calls,
            COALESCE(SUM(cost_usd), 0.0) AS cost_usd,
            SUM(CASE WHEN cache_hit = 1 THEN 1 ELSE 0 END) AS cache_hits,
            COALESCE(SUM(saved_usd), 0.0) AS saved_usd
        FROM api_usage_events
        WHERE timestamp BETWEEN :startDate AND :endDate AND tour_run_id IS NOT NULL
        GROUP BY tour_run_id
        ORDER BY cost_usd DESC
    """)
    suspend fun getUsageByTourRun(startDate: Long, endDate: Long): List<UsageAggregate>

    @Query("""
        SELECT strftime('%Y-%m-%d', timestamp / 1000, 'unixepoch', 'localtime') AS day,
            SUM(CASE WHEN cache_hit = 0 THEN request_count ELSE 0 END) AS calls,
            COALESCE(SUM(cost_usd), 0.0) AS cost_usd,
            COALESCE(SUM(saved_usd), 0.0) AS saved_usd
        FROM api_usage_events
        WHERE timestamp BETWEEN :startDate AND :endDate
        GROUP BY day
        ORDER BY day DESC
    """)
    suspend fun getUsageByDay(startDate: Long, endDate: Long): List<DailyUsageAggregate>

    @Query("SELECT COALESCE(SUM(cost_usd), 0.0) FROM api_usage_events WHERE tour_run_id = :tourRunId")
    suspend fun getCostForTourRun(tourRunId: String): Double

    @Query("DELETE FROM api_usage_events WHERE timestamp < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long): Int
}

/**
 * Aggregated ledger row (shared by all GROUP BY report queries).
 */
data class UsageAggregate(
    @ColumnInfo(name = "group_key")
    val key: String,

    @ColumnInfo(name = "calls")
    val calls: Int,

    @ColumnInfo(name = "cost_usd")
    val costUsd: Double,

    @ColumnInfo(name = "cache_hits")
    val cacheHits: Int,

    @ColumnInfo(name = "saved_usd")
    val savedUsd: Double
)

/**
 * Aggregated ledger row for one calendar day.
 */
data class DailyUsageAggregate(
    @ColumnInfo(name = "day")
    val day: String,

    @ColumnInfo(name = "calls")
    val calls: Int,

    @ColumnInfo(name = "cost_usd")
    val costUsd: Double,

    @ColumnInfo(name = "saved_usd")
    val savedUsd: Double
)

/**
 * DAO for cached AI completions.
 */
@Dao
interface ApiResponseCacheDao {

    @Query("SELECT * FROM api_response_cache WHERE cache_key = :cacheKey AND created_at >= :minCreatedAt")
    suspend fun get(cacheKey: String, minCreatedAt: Long): ApiResponseCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: ApiResponseCacheEntity)

    @Query("UPDATE api_response_cache SET hit_count = hit_count + 1, last_hit_at = :timestamp WHERE cache_key = :cacheKey")
    suspend fun recordHit(cacheKey: String, timestamp: Long)

    @Query("DELETE FROM api_response_cache WHERE last_hit_at < :cutoff")
    suspend fun deleteUnusedSince(cutoff: Long): Int
}

/**
 * DAO for tour runs (tour history).
 */
@Dao
interface TourRunDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(run: TourRunEntity)

    @Query("SELECT * FROM tour_runs WHERE id = :id")
    suspend fun getById(id: String): TourRunEntity?

    @Query("""
        UPDATE tour_runs
        SET ended_at = :endedAt, completed = :completed, pois_narrated = :poisNarrated, distance_miles = :distanceMiles
        WHERE id = :id
    """)
    suspend fun finish(id: String, endedAt: Long, completed: Boolean, poisNarrated: Int, distanceMiles: Double)

    @Query("SELECT * FROM tour_runs ORDER BY started_at DESC")
    suspend fun getAll(): List<TourRunEntity>

    @Query("SELECT * FROM tour_runs ORDER BY started_at DESC")
    fun getAllFlow(): Flow<List<TourRunEntity>>

    @Query("DELETE FROM tour_runs WHERE id = :id")
    suspend fun deleteById(id: String)
}
