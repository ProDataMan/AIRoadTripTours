package com.airoadtrip.domain.repository

import com.airoadtrip.domain.model.Vehicle
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for vehicle management.
 * Provides CRUD operations and queries for user's electric vehicles.
 */
interface VehicleRepository {

    /**
     * Flow of all vehicles for the current user.
     */
    val vehiclesFlow: Flow<List<Vehicle>>

    /**
     * Flow of the currently active vehicle.
     */
    val activeVehicleFlow: Flow<Vehicle?>

    /**
     * Adds a new vehicle to the user's fleet.
     *
     * @param vehicle The vehicle to add
     * @return The added vehicle with generated ID if needed
     */
    suspend fun addVehicle(vehicle: Vehicle): Vehicle

    /**
     * Updates an existing vehicle.
     *
     * @param vehicle The vehicle to update
     * @return The updated vehicle
     */
    suspend fun updateVehicle(vehicle: Vehicle): Vehicle

    /**
     * Deletes a vehicle from the user's fleet.
     *
     * @param vehicleId The ID of the vehicle to delete
     */
    suspend fun deleteVehicle(vehicleId: String)

    /**
     * Gets a vehicle by its ID.
     *
     * @param vehicleId The vehicle ID
     * @return The vehicle if found, null otherwise
     */
    suspend fun getVehicleById(vehicleId: String): Vehicle?

    /**
     * Gets all vehicles for the current user.
     *
     * @return List of all vehicles
     */
    suspend fun getAllVehicles(): List<Vehicle>

    /**
     * Gets the currently active vehicle.
     *
     * @return The active vehicle if one is set, null otherwise
     */
    suspend fun getActiveVehicle(): Vehicle?

    /**
     * Sets a vehicle as active for tour planning.
     * Only one vehicle can be active at a time.
     *
     * @param vehicleId The ID of the vehicle to make active
     */
    suspend fun setActiveVehicle(vehicleId: String)

    /**
     * Checks if there are any vehicles in the fleet.
     *
     * @return True if at least one vehicle exists, false otherwise
     */
    suspend fun hasVehicles(): Boolean

    /**
     * Gets all unique vehicle makes in the fleet.
     *
     * @return List of unique makes (e.g., ["Tesla", "Rivian"])
     */
    suspend fun getAllMakes(): List<String>

    /**
     * Gets vehicles by manufacturer.
     *
     * @param make The manufacturer name (e.g., "Tesla")
     * @return List of vehicles from that manufacturer
     */
    suspend fun getVehiclesByMake(make: String): List<Vehicle>

    /**
     * Gets the count of vehicles in the fleet.
     *
     * @return Total number of vehicles
     */
    suspend fun getVehicleCount(): Int

    /**
     * Clears all vehicles from the fleet.
     * Use with caution - this is a destructive operation.
     */
    suspend fun clearAllVehicles()
}
