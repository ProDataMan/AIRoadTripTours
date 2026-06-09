package com.airoadtrip.data.repository

import com.airoadtrip.data.db.dao.VehicleDao
import com.airoadtrip.data.db.entity.VehicleEntity
import com.airoadtrip.domain.model.Vehicle
import com.airoadtrip.domain.repository.VehicleRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of VehicleRepository using Room database.
 * Manages vehicle data persistence and active vehicle state.
 */
@Singleton
class VehicleRepositoryImpl @Inject constructor(
    private val vehicleDao: VehicleDao
) : VehicleRepository {

    override val vehiclesFlow: Flow<List<Vehicle>> =
        vehicleDao.getAllVehiclesFlow().map { entities ->
            entities.map { it.toDomain() }
        }

    override val activeVehicleFlow: Flow<Vehicle?> =
        vehicleDao.getActiveVehicleFlow().map { entity ->
            entity?.toDomain()
        }

    override suspend fun addVehicle(vehicle: Vehicle): Vehicle = withContext(Dispatchers.IO) {
        val entity = VehicleEntity.fromDomain(vehicle)
        vehicleDao.insert(entity)

        // If this is the first vehicle, make it active
        val count = vehicleDao.getVehicleCount()
        if (count == 1) {
            vehicleDao.setActiveVehicle(vehicle.id.toString())
        }

        vehicle
    }

    override suspend fun updateVehicle(vehicle: Vehicle): Vehicle = withContext(Dispatchers.IO) {
        val entity = VehicleEntity.fromDomain(vehicle)
        vehicleDao.update(entity)
        vehicle
    }

    override suspend fun deleteVehicle(vehicleId: String): Unit = withContext(Dispatchers.IO) {
        val wasActive = vehicleDao.getActiveVehicle()?.id == vehicleId
        vehicleDao.deleteById(vehicleId)

        // If the deleted vehicle was active, make the first remaining vehicle active
        if (wasActive) {
            val remainingVehicles = vehicleDao.getAllVehicles()
            if (remainingVehicles.isNotEmpty()) {
                vehicleDao.setActiveVehicle(remainingVehicles.first().id)
            }
        }
    }

    override suspend fun getVehicleById(vehicleId: String): Vehicle? = withContext(Dispatchers.IO) {
        vehicleDao.getVehicleById(vehicleId)?.toDomain()
    }

    override suspend fun getAllVehicles(): List<Vehicle> = withContext(Dispatchers.IO) {
        vehicleDao.getAllVehicles().map { it.toDomain() }
    }

    override suspend fun getActiveVehicle(): Vehicle? = withContext(Dispatchers.IO) {
        vehicleDao.getActiveVehicle()?.toDomain()
    }

    override suspend fun setActiveVehicle(vehicleId: String): Unit = withContext(Dispatchers.IO) {
        vehicleDao.setActiveVehicle(vehicleId)
    }

    override suspend fun hasVehicles(): Boolean = withContext(Dispatchers.IO) {
        vehicleDao.getVehicleCount() > 0
    }

    override suspend fun getAllMakes(): List<String> = withContext(Dispatchers.IO) {
        vehicleDao.getAllMakes()
    }

    override suspend fun getVehiclesByMake(make: String): List<Vehicle> = withContext(Dispatchers.IO) {
        vehicleDao.getVehiclesByMake(make).map { it.toDomain() }
    }

    override suspend fun getVehicleCount(): Int = withContext(Dispatchers.IO) {
        vehicleDao.getVehicleCount()
    }

    override suspend fun clearAllVehicles(): Unit = withContext(Dispatchers.IO) {
        vehicleDao.deleteAll()
    }
}
