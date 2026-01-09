package com.airoadtrip.domain.model

import com.airoadtrip.core.models.POI

/**
 * Result from proximity monitoring.
 */
data class ProximityMonitoringResult(
    val poi: POI,
    val distanceMiles: Double,
    val estimatedTimeSeconds: Double,
    val shouldTrigger: Boolean = false,
    val phase: ProximityPhase = ProximityPhase.PENDING
)

/**
 * Proximity monitoring phase.
 */
enum class ProximityPhase {
    PENDING,
    APPROACHING,  // 3-5 minutes away
    DETAILED,     // 1-2 minutes away
    ARRIVAL,      // < 1 minute away
    PASSED        // User passed the POI
}
