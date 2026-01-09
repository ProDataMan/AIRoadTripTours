package com.airoadtrip.data.manager

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Monitors proximity to POIs and determines when to trigger narrations.
 *
 * Provides proximity-based logic for triggering narration phases during tour playback.
 */
@Singleton
class ProximityMonitor @Inject constructor() {

    /**
     * Average driving speed in mph (used when actual speed unavailable).
     */
    private val defaultSpeedMph: Double = 45.0

    /**
     * Calculates estimated time to arrival in seconds with optional traffic adjustment.
     *
     * @param currentLocation Current user location
     * @param poi Target POI
     * @param currentSpeedMph Current speed in mph (null uses default)
     * @param trafficDelaySeconds Optional traffic delay to add to ETA
     * @return Estimated time to arrival in seconds
     */
    fun estimatedTimeToArrival(
        currentLocation: Location,
        poi: POI,
        currentSpeedMph: Double?,
        trafficDelaySeconds: Long? = null
    ): Long {
        val distanceMiles = currentLocation.distanceTo(poi.location)
        val speed = currentSpeedMph ?: defaultSpeedMph

        if (speed <= 0) {
            return Long.MAX_VALUE // Stationary
        }

        val hours = distanceMiles / speed
        val baseEtaSeconds = (hours * 3600).toLong()

        // Add traffic delay if available
        return if (trafficDelaySeconds != null && trafficDelaySeconds > 0) {
            baseEtaSeconds + trafficDelaySeconds
        } else {
            baseEtaSeconds
        }
    }

    /**
     * Calculates traffic-adjusted ETA using real-time traffic data.
     *
     * This method integrates with NavigationService to fetch traffic-aware routes.
     *
     * @param currentLocation Current user location
     * @param poi Target POI
     * @param currentSpeedMph Current speed in mph
     * @return Traffic-adjusted ETA in seconds
     */
    suspend fun calculateTrafficAwareETA(
        currentLocation: Location,
        poi: POI,
        currentSpeedMph: Double?
    ): Long {
        // In real implementation, this would call NavigationService.getRoute()
        // to fetch traffic data from Google Maps Directions API
        // For now, return base ETA
        return estimatedTimeToArrival(currentLocation, poi, currentSpeedMph)
    }

    /**
     * Determines if approaching/teaser narration should be triggered.
     * Triggers when 3-5 minutes away from POI.
     *
     * @param distanceMiles Distance to POI in miles
     * @param etaSeconds Estimated time to arrival in seconds
     * @return True if teaser should be triggered
     */
    fun shouldTriggerTeaser(
        distanceMiles: Double,
        etaSeconds: Long
    ): Boolean {
        // Trigger between 3-5 minutes (180-300 seconds)
        return etaSeconds in 180..300 && etaSeconds != Long.MAX_VALUE
    }

    /**
     * Determines if detailed narration should be triggered.
     * Triggers when 1-2 minutes away from POI.
     *
     * @param distanceMiles Distance to POI in miles
     * @param etaSeconds Estimated time to arrival in seconds
     * @return True if detailed narration should be triggered
     */
    fun shouldTriggerDetailed(
        distanceMiles: Double,
        etaSeconds: Long
    ): Boolean {
        // Trigger between 1-2 minutes (60-120 seconds)
        return etaSeconds in 60..120 && etaSeconds != Long.MAX_VALUE
    }

    /**
     * Determines if arrival prompt should be triggered.
     * Triggers when < 1 minute away from POI.
     *
     * @param distanceMiles Distance to POI in miles
     * @param etaSeconds Estimated time to arrival in seconds
     * @return True if arrival prompt should be triggered
     */
    fun shouldTriggerArrival(
        distanceMiles: Double,
        etaSeconds: Long
    ): Boolean {
        // Trigger when less than 1 minute (< 60 seconds) or within 0.5 miles
        return (etaSeconds < 60 && etaSeconds != Long.MAX_VALUE) || distanceMiles < 0.5
    }

    /**
     * Determines if user has passed the POI.
     * This happens when distance starts increasing after being close.
     *
     * @param currentDistance Current distance to POI in miles
     * @param previousDistance Previous distance to POI in miles
     * @return True if user has passed the POI
     */
    fun hasPassedPOI(
        currentDistance: Double,
        previousDistance: Double
    ): Boolean {
        // User passed if distance is increasing and they were close
        return currentDistance > previousDistance && previousDistance < 0.5
    }

    /**
     * Determines next narration phase based on current proximity and session state.
     *
     * @param currentLocation Current user location
     * @param poi Target POI
     * @param currentSpeedMph Current speed in mph
     * @param currentPhase Current narration phase
     * @param teaserPlayed Whether teaser has been played
     * @param detailedPlayed Whether detailed narration has been played
     * @param arrivalPromptPlayed Whether arrival prompt has been played
     * @param userWantsMore Whether user requested more information (null = not answered)
     * @return Next appropriate narration phase
     */
    fun determineNextPhase(
        currentLocation: Location,
        poi: POI,
        currentSpeedMph: Double?,
        currentPhase: NarrationPhase,
        teaserPlayed: Boolean,
        detailedPlayed: Boolean,
        arrivalPromptPlayed: Boolean,
        userWantsMore: Boolean?
    ): NarrationPhase {
        val distance = currentLocation.distanceTo(poi.location)
        val eta = estimatedTimeToArrival(currentLocation, poi, currentSpeedMph)

        // Already in guided tour
        if (currentPhase == NarrationPhase.GUIDED_TOUR) {
            return NarrationPhase.GUIDED_TOUR
        }

        // User passed POI
        if (currentPhase != NarrationPhase.PENDING && distance > 2.0) {
            return NarrationPhase.PASSED
        }

        // Check if should trigger arrival
        if (!arrivalPromptPlayed &&
            detailedPlayed &&
            shouldTriggerArrival(distance, eta)) {
            return NarrationPhase.ARRIVAL
        }

        // Check if should trigger detailed
        if (!detailedPlayed &&
            teaserPlayed &&
            userWantsMore == true &&
            shouldTriggerDetailed(distance, eta)) {
            return NarrationPhase.DETAILED
        }

        // Check if should trigger teaser
        if (!teaserPlayed &&
            shouldTriggerTeaser(distance, eta)) {
            return NarrationPhase.APPROACHING
        }

        return currentPhase
    }
}

/**
 * Narration phases during POI approach.
 */
enum class NarrationPhase {
    /** Waiting to approach POI */
    PENDING,

    /** Approaching POI (3-5 minutes away) - teaser narration */
    APPROACHING,

    /** Near POI (1-2 minutes away) - detailed narration */
    DETAILED,

    /** Arriving at POI (< 1 minute away) - arrival prompt */
    ARRIVAL,

    /** Playing guided tour at POI location */
    GUIDED_TOUR,

    /** User has passed the POI */
    PASSED
}
