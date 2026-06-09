package com.airoadtrip.data.db.dao

import androidx.room.*
import com.airoadtrip.data.db.entity.VehicleEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO for vehicle database operations.
 * Provides CRUD operations and queries for vehicle management.
 */
@Dao
interface VehicleDao {

    // MARK: - Create/Update/Delete

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vehicle: VehicleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(vehicles: List<VehicleEntity>)

    @Update
    suspend fun update(vehicle: VehicleEntity)

    @Delete
    suspend fun delete(vehicle: VehicleEntity)

    @Query("DELETE FROM vehicles WHERE id = :vehicleId")
    suspend fun deleteById(vehicleId: String)

    @Query("DELETE FROM vehicles")
    suspend fun deleteAll()

    // MARK: - Queries

    @Query("SELECT * FROM vehicles WHERE id = :vehicleId")
    suspend fun getVehicleById(vehicleId: String): VehicleEntity?

    @Query("SELECT * FROM vehicles ORDER BY is_active DESC, year DESC, make ASC")
    suspend fun getAllVehicles(): List<VehicleEntity>

    @Query("SELECT * FROM vehicles ORDER BY is_active DESC, year DESC, make ASC")
    fun getAllVehiclesFlow(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles WHERE is_active = 1 LIMIT 1")
    suspend fun getActiveVehicle(): VehicleEntity?

    @Query("SELECT * FROM vehicles WHERE is_active = 1 LIMIT 1")
    fun getActiveVehicleFlow(): Flow<VehicleEntity?>

    @Query("SELECT * FROM vehicles WHERE make = :make ORDER BY year DESC, model ASC")
    suspend fun getVehiclesByMake(make: String): List<VehicleEntity>

    @Query("SELECT * FROM vehicles WHERE year >= :minYear ORDER BY year DESC, make ASC")
    suspend fun getVehiclesByMinYear(minYear: Int): List<VehicleEntity>

    @Query("SELECT COUNT(*) FROM vehicles")
    suspend fun getVehicleCount(): Int

    @Query("SELECT EXISTS(SELECT 1 FROM vehicles WHERE is_active = 1)")
    suspend fun hasActiveVehicle(): Boolean

    // MARK: - Active Vehicle Management

    /**
     * Sets a vehicle as active and deactivates all others.
     * This is a transaction to ensure only one active vehicle at a time.
     */
    @Transaction
    suspend fun setActiveVehicle(vehicleId: String) {
        deactivateAllVehicles()
        activateVehicle(vehicleId)
    }

    @Query("UPDATE vehicles SET is_active = 0")
    suspend fun deactivateAllVehicles()

    @Query("UPDATE vehicles SET is_active = 1 WHERE id = :vehicleId")
    suspend fun activateVehicle(vehicleId: String)

    // MARK: - Statistics

    @Query("SELECT AVG(estimated_range_miles) FROM vehicles")
    suspend fun getAverageRange(): Double

    @Query("SELECT MAX(estimated_range_miles) FROM vehicles")
    suspend fun getMaxRange(): Double

    @Query("SELECT AVG(battery_capacity_kwh) FROM vehicles")
    suspend fun getAverageBatteryCapacity(): Double

    @Query("SELECT DISTINCT make FROM vehicles ORDER BY make ASC")
    suspend fun getAllMakes(): List<String>

    @Query("SELECT COUNT(DISTINCT make) FROM vehicles")
    suspend fun getUniqueMakeCount(): Int
}
