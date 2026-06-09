package com.airoadtrip.domain.model

import java.util.UUID

/**
 * Types of EV charging ports.
 */
enum class ChargingPortType {
    TESLA,        // Tesla connector
    CCS,          // Combined Charging System
    CHADEMO,      // CHAdeMO
    J1772,        // Level 1 & 2 (J1772)
    NACS          // North American Charging Standard
}

/**
 * Represents an electric vehicle profile with specifications and charging capabilities.
 *
 * @property id Unique identifier for the vehicle
 * @property make Vehicle manufacturer (e.g., "Tesla", "Rivian")
 * @property model Vehicle model name (e.g., "Model 3", "R1T")
 * @property year Model year
 * @property batteryCapacityKWh Battery capacity in kilowatt-hours (kWh)
 * @property chargingPorts Set of supported charging port types
 * @property estimatedRangeMiles Estimated range in miles on full charge (EPA rating)
 * @property consumptionRateKWhPerMile Energy consumption rate in kWh per mile
 * @property isActive Whether this is the currently active vehicle for tour planning
 */
data class Vehicle(
    val id: UUID = UUID.randomUUID(),
    val make: String,
    val model: String,
    val year: Int,
    val batteryCapacityKWh: Double,
    val chargingPorts: Set<ChargingPortType>,
    val estimatedRangeMiles: Double,
    val consumptionRateKWhPerMile: Double,
    val isActive: Boolean = false
) {
    /**
     * Returns a display name for the vehicle.
     * Format: "Year Make Model" (e.g., "2024 Tesla Model 3")
     */
    fun displayName(): String = "$year $make $model"

    /**
     * Returns a formatted range string.
     * Format: "XXX mi" (e.g., "272 mi")
     */
    fun formattedRange(): String = "${estimatedRangeMiles.toInt()} mi"

    /**
     * Returns a formatted battery capacity string.
     * Format: "XX.X kWh" (e.g., "75.0 kWh")
     */
    fun formattedBatteryCapacity(): String = "${"%.1f".format(batteryCapacityKWh)} kWh"
}
