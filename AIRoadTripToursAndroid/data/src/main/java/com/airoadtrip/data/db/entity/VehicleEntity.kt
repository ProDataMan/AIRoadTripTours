package com.airoadtrip.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.airoadtrip.domain.model.ChargingPortType
import com.airoadtrip.domain.model.Vehicle
import java.util.UUID

/**
 * Room database entity for storing vehicle profiles.
 */
@Entity(tableName = "vehicles")
@TypeConverters(VehicleEntity.Converters::class)
data class VehicleEntity(
    @PrimaryKey
    val id: String,
    val make: String,
    val model: String,
    val year: Int,
    @ColumnInfo(name = "battery_capacity_kwh")
    val batteryCapacityKWh: Double,
    @ColumnInfo(name = "charging_ports")
    val chargingPorts: String, // Comma-separated charging port types
    @ColumnInfo(name = "estimated_range_miles")
    val estimatedRangeMiles: Double,
    @ColumnInfo(name = "consumption_rate_kwh_per_mile")
    val consumptionRateKWhPerMile: Double,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean
) {
    /**
     * Converts VehicleEntity to domain model.
     */
    fun toDomain(): Vehicle {
        val ports = if (chargingPorts.isBlank()) {
            emptySet()
        } else {
            chargingPorts.split(",")
                .mapNotNull { portName ->
                    try {
                        ChargingPortType.valueOf(portName.trim())
                    } catch (e: IllegalArgumentException) {
                        null
                    }
                }
                .toSet()
        }

        return Vehicle(
            id = UUID.fromString(id),
            make = make,
            model = model,
            year = year,
            batteryCapacityKWh = batteryCapacityKWh,
            chargingPorts = ports,
            estimatedRangeMiles = estimatedRangeMiles,
            consumptionRateKWhPerMile = consumptionRateKWhPerMile,
            isActive = isActive
        )
    }

    companion object {
        /**
         * Converts domain model to VehicleEntity.
         */
        fun fromDomain(vehicle: Vehicle): VehicleEntity {
            return VehicleEntity(
                id = vehicle.id.toString(),
                make = vehicle.make,
                model = vehicle.model,
                year = vehicle.year,
                batteryCapacityKWh = vehicle.batteryCapacityKWh,
                chargingPorts = vehicle.chargingPorts.joinToString(",") { it.name },
                estimatedRangeMiles = vehicle.estimatedRangeMiles,
                consumptionRateKWhPerMile = vehicle.consumptionRateKWhPerMile,
                isActive = vehicle.isActive
            )
        }
    }

    /**
     * Type converters for complex fields.
     */
    class Converters {
        @TypeConverter
        fun fromChargingPorts(value: Set<ChargingPortType>): String {
            return value.joinToString(",") { it.name }
        }

        @TypeConverter
        fun toChargingPorts(value: String): Set<ChargingPortType> {
            if (value.isBlank()) return emptySet()
            return value.split(",")
                .mapNotNull { portName ->
                    try {
                        ChargingPortType.valueOf(portName.trim())
                    } catch (e: IllegalArgumentException) {
                        null
                    }
                }
                .toSet()
        }
    }
}
