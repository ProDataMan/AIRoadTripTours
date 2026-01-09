package com.airoadtrip.data.db.dao

import androidx.room.*
import com.airoadtrip.data.db.entity.TourEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO for Tour persistence operations.
 */
@Dao
interface TourDao {

    /**
     * Insert a tour.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tour: TourEntity)

    /**
     * Update a tour.
     */
    @Update
    suspend fun update(tour: TourEntity)

    /**
     * Delete a tour.
     */
    @Delete
    suspend fun delete(tour: TourEntity)

    /**
     * Delete a tour by ID.
     */
    @Query("DELETE FROM tours WHERE id = :tourId")
    suspend fun deleteById(tourId: String)

    /**
     * Get a tour by ID.
     */
    @Query("SELECT * FROM tours WHERE id = :tourId")
    suspend fun getById(tourId: String): TourEntity?

    /**
     * Get all tours ordered by creation date (newest first).
     */
    @Query("SELECT * FROM tours ORDER BY created_at DESC")
    suspend fun getAllTours(): List<TourEntity>

    /**
     * Get all tours as a flow (for reactive updates).
     */
    @Query("SELECT * FROM tours ORDER BY created_at DESC")
    fun getAllToursFlow(): Flow<List<TourEntity>>

    /**
     * Get tours created after a specific timestamp.
     */
    @Query("SELECT * FROM tours WHERE created_at >= :timestamp ORDER BY created_at DESC")
    suspend fun getToursCreatedAfter(timestamp: Long): List<TourEntity>

    /**
     * Delete all tours.
     */
    @Query("DELETE FROM tours")
    suspend fun deleteAll()

    /**
     * Get tour count.
     */
    @Query("SELECT COUNT(*) FROM tours")
    suspend fun getTourCount(): Int
}
