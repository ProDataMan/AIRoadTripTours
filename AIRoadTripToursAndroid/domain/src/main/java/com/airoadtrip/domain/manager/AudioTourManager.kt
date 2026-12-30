package com.airoadtrip.domain.manager

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.Tour
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.model.ActiveTour
import com.airoadtrip.domain.model.Narration
import com.airoadtrip.domain.model.NarrationSession
import com.airoadtrip.domain.model.PlaybackState
import com.airoadtrip.domain.model.TourProgress
import kotlinx.coroutines.flow.Flow

/**
 * Manager for coordinating audio tour playback and proximity-based narrations.
 *
 * This is an interface to be implemented by the data or domain layer.
 * Coordinates narration playback based on user location and tour progress.
 */
interface AudioTourManager {
    // Flow properties
    val currentPOI: Flow<POI?>
    val playbackState: Flow<PlaybackState>
    val sessions: Flow<List<NarrationSession>>
    val currentSessionIndex: Flow<Int>
    val currentNarration: Flow<Narration?>
    val isMonitoring: Flow<Boolean>
    val currentLocation: Flow<Location?>
    val currentSpeedMph: Flow<Double?>
    val tourProgress: Flow<TourProgress>

    /**
     * Handles a geofence transition for a POI.
     *
     * @param poiId POI the geofence belongs to
     * @param zone Zone name: "teaser", "detailed", "arrival" or "exit"
     * @param transition "enter", "exit" or "dwell"
     */
    fun onGeofenceEvent(poiId: String, zone: String, transition: String)

    /**
     * Updates the current location to check for proximity-triggered narrations.
     *
     * @param currentLocation Current user location
     * @param currentSpeed Optional current speed in mph
     */
    fun updateProximity(currentLocation: Location, currentSpeed: Double?)

    /**
     * Starts the audio tour with the given tour ID.
     *
     * @param tourId ID of the tour to start
     */
    fun startTour(tourId: String)

    /**
     * Pauses the current narration playback.
     */
    fun pauseNarration()

    /**
     * Resumes the current narration playback.
     */
    fun resumeNarration()

    /**
     * Stops the audio tour and cleans up resources.
     */
    fun stopTour()

    /**
     * Checks if a tour is currently active.
     *
     * @return true if a tour is active, false otherwise
     */
    fun isTourActive(): Boolean

    /**
     * ID of the tour currently loaded, or null.
     */
    fun activeTourId(): String?

    /**
     * Initialize the audio tour manager with a tour.
     */
    suspend fun initialize(tour: Tour): Result<Unit>

    /**
     * Prepare a tour for playback.
     */
    suspend fun prepareTour(activeTour: ActiveTour): Result<Unit>

    /**
     * Start monitoring proximity to POIs in tour.
     */
    suspend fun startMonitoring(pois: List<POI>): Result<Unit>

    /**
     * Stop monitoring proximity.
     */
    fun stopMonitoring()

    /**
     * Update current location for proximity calculations.
     */
    fun updateLocation(location: Location)

    /**
     * Play narration for a POI.
     */
    suspend fun playNarration(poi: POI)

    /**
     * Play a specific narration.
     */
    suspend fun playNarration(narration: Narration)

    /**
     * Pause current narration.
     */
    fun pause()

    /**
     * Resume paused narration.
     */
    fun resume()

    /**
     * Skip to next narration.
     */
    fun skipNarration()

    /**
     * Set user wants more detail.
     */
    fun setUserWantsMore(wantsMore: Boolean)

    /**
     * Stop current narration.
     */
    fun stopNarration()

    /**
     * Stop playback completely.
     */
    fun stopPlayback()

    /**
     * Shutdown the manager.
     */
    fun shutdown()
}
