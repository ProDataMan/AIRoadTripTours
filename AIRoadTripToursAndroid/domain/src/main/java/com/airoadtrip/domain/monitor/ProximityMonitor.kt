package com.airoadtrip.domain.monitor

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Monitors proximity to POIs and determines when to trigger narrations.
 *
 * Ported from iOS ProximityMonitor actor.
 * Uses distance and estimated time of arrival (ETA) to trigger narration phases.
 */
@Singleton
class ProximityMonitor @Inject constructor() {

    /**
     * Average driving speed in mph (used when actual speed unavailable).
     */
    private val defaultSpeed: Double = 45.0

    /**
     * Calculates estimated time to arrival in seconds.
     *
     * @param currentLocation Current user location
     * @param poi Target POI
     * @param currentSpeed Current speed in mph (null uses default)
     * @return ETA in seconds
     */
    fun estimatedTimeToArrival(
        currentLocation: Location,
        poi: POI,
        currentSpeed: Double?
    ): Double {
        val distanceMiles = currentLocation.distanceTo(poi.location)
        val speed = currentSpeed ?: defaultSpeed

        if (speed <= 0) {
            return Double.POSITIVE_INFINITY // Stationary
        }

        val hours = distanceMiles / speed
        return hours * 3600 // Convert to seconds
    }

    /**
     * Determines if teaser narration should be triggered.
     * Triggers when 3-5 minutes away from POI.
     *
     * @param distanceMiles Distance to POI in miles
     * @param eta Estimated time to arrival in seconds
     * @return True if teaser should trigger
     */
    fun shouldTriggerTeaser(
        distanceMiles: Double,
        eta: Double
    ): Boolean {
        // Trigger between 3-5 minutes (180-300 seconds)
        return eta >= 180 && eta <= 300 && eta.isFinite()
    }

    /**
     * Determines if detailed narration should be triggered.
     * Triggers when 1-2 minutes away from POI.
     *
     * @param distanceMiles Distance to POI in miles
     * @param eta Estimated time to arrival in seconds
     * @return True if detailed should trigger
     */
    fun shouldTriggerDetailed(
        distanceMiles: Double,
        eta: Double
    ): Boolean {
        // Trigger between 1-2 minutes (60-120 seconds)
        return eta >= 60 && eta <= 120 && eta.isFinite()
    }

    /**
     * Determines if arrival prompt should be triggered.
     * Triggers when < 1 minute away from POI.
     *
     * @param distanceMiles Distance to POI in miles
     * @param eta Estimated time to arrival in seconds
     * @return True if arrival prompt should trigger
     */
    fun shouldTriggerArrival(
        distanceMiles: Double,
        eta: Double
    ): Boolean {
        // Trigger when less than 1 minute (< 60 seconds) or within 0.5 miles
        return (eta < 60 && eta.isFinite()) || distanceMiles < 0.5
    }

    /**
     * Determines if user has passed the POI.
     * This happens when distance starts increasing after being close.
     *
     * @param currentDistance Current distance to POI in miles
     * @param previousDistance Previous distance to POI in miles
     * @return True if user passed the POI
     */
    fun hasPassedPOI(
        currentDistance: Double,
        previousDistance: Double
    ): Boolean {
        // User passed if distance is increasing and they were close
        return currentDistance > previousDistance && previousDistance < 0.5
    }

    /**
     * Calculates trigger thresholds for a given speed.
     *
     * @param speed Current speed in mph
     * @return Map of phase to trigger distance in miles
     */
    fun calculateTriggerDistances(speed: Double): Map<NarrationPhase, Double> {
        val effectiveSpeed = if (speed > 0) speed else defaultSpeed

        return mapOf(
            NarrationPhase.APPROACHING to (effectiveSpeed * 5 / 60), // 5 min
            NarrationPhase.DETAILED to (effectiveSpeed * 2 / 60),     // 2 min
            NarrationPhase.ARRIVAL to (effectiveSpeed * 1 / 60)       // 1 min
        )
    }

    /**
     * Narration phase enum matching iOS implementation.
     */
    enum class NarrationPhase {
        PENDING,        // Not yet started
        APPROACHING,    // Teaser narration (3-5 min away)
        DETAILED,       // Detailed narration (1-2 min away)
        ARRIVAL,        // Arrival prompt (< 1 min away)
        GUIDED_TOUR,    // User stopped for guided tour
        PASSED          // User passed the POI
    }
}
