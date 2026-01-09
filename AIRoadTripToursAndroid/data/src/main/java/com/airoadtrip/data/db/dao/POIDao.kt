package com.airoadtrip.data.db.dao

import androidx.room.*
import com.airoadtrip.data.db.entity.POIEntity
import com.airoadtrip.core.models.POICategory
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for POI operations.
 */
@Dao
interface POIDao {

    /**
     * Insert or replace a POI.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(poi: POIEntity)

    /**
     * Insert or replace multiple POIs.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(pois: List<POIEntity>)

    /**
     * Get a POI by ID.
     */
    @Query("SELECT * FROM pois WHERE id = :id")
    suspend fun getById(id: String): POIEntity?

    /**
     * Get all POIs as a Flow for reactive updates.
     */
    @Query("SELECT * FROM pois ORDER BY cached_at DESC")
    fun getAllFlow(): Flow<List<POIEntity>>

    /**
     * Get POIs by category.
     */
    @Query("SELECT * FROM pois WHERE category = :category ORDER BY cached_at DESC")
    fun getByCategory(category: POICategory): Flow<List<POIEntity>>

    /**
     * Get POIs within a bounding box.
     *
     * @param minLat Minimum latitude
     * @param maxLat Maximum latitude
     * @param minLon Minimum longitude
     * @param maxLon Maximum longitude
     */
    @Query("""
        SELECT * FROM pois
        WHERE latitude BETWEEN :minLat AND :maxLat
        AND longitude BETWEEN :minLon AND :maxLon
        ORDER BY cached_at DESC
    """)
    suspend fun getInBounds(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double
    ): List<POIEntity>

    /**
     * Delete a POI by ID.
     */
    @Query("DELETE FROM pois WHERE id = :id")
    suspend fun deleteById(id: String)

    /**
     * Delete all POIs.
     */
    @Query("DELETE FROM pois")
    suspend fun deleteAll()

    /**
     * Delete POIs older than the specified timestamp.
     */
    @Query("DELETE FROM pois WHERE cached_at < :timestamp")
    suspend fun deleteOlderThan(timestamp: Long)

    /**
     * Get count of cached POIs.
     */
    @Query("SELECT COUNT(*) FROM pois")
    suspend fun getCount(): Int
}
