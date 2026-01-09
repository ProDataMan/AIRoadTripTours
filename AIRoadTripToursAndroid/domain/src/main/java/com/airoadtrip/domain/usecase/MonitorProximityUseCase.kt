package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.domain.monitor.ProximityMonitor
import javax.inject.Inject

/**
 * Use case for monitoring proximity to POIs and determining trigger phases.
 */
class MonitorProximityUseCase @Inject constructor(
    private val proximityMonitor: ProximityMonitor
) {
    /**
     * Primary invoke operator for proximity monitoring.
     * Returns estimated time to arrival in seconds.
     */
    operator fun invoke(
        currentLocation: Location,
        poi: POI,
        currentSpeed: Double? = null
    ): Double {
        return estimateTimeToArrival(currentLocation, poi, currentSpeed)
    }

    /**
     * Calculate estimated time to arrival for a POI.
     */
    fun estimateTimeToArrival(
        currentLocation: Location,
        poi: POI,
        currentSpeed: Double? = null
    ): Double {
        return proximityMonitor.estimatedTimeToArrival(currentLocation, poi, currentSpeed)
    }

    /**
     * Check if teaser narration should be triggered.
     */
    fun shouldTriggerTeaser(distanceMiles: Double, eta: Double): Boolean {
        return proximityMonitor.shouldTriggerTeaser(distanceMiles, eta)
    }

    /**
     * Check if detailed narration should be triggered.
     */
    fun shouldTriggerDetailed(distanceMiles: Double, eta: Double): Boolean {
        return proximityMonitor.shouldTriggerDetailed(distanceMiles, eta)
    }

    /**
     * Check if arrival prompt should be triggered.
     */
    fun shouldTriggerArrival(distanceMiles: Double, eta: Double): Boolean {
        return proximityMonitor.shouldTriggerArrival(distanceMiles, eta)
    }

    /**
     * Check if user has passed a POI.
     */
    fun hasPassedPOI(currentDistance: Double, previousDistance: Double): Boolean {
        return proximityMonitor.hasPassedPOI(currentDistance, previousDistance)
    }
}
