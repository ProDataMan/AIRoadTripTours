package com.airoadtrip.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.Tour
import com.airoadtrip.domain.model.Narration
import com.airoadtrip.domain.manager.AudioTourManager
import com.airoadtrip.domain.model.NarrationSession
import com.airoadtrip.domain.model.PlaybackState
import com.airoadtrip.domain.model.TourProgress
import com.airoadtrip.domain.service.LocationService
import com.airoadtrip.domain.service.NavigationService
import com.airoadtrip.domain.service.RouteInfo
import com.airoadtrip.data.manager.RouteAdherenceMonitor
import com.airoadtrip.data.manager.RouteAdherenceStatus
import com.airoadtrip.data.service.GeofencingService
import com.airoadtrip.service.TourAudioService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for active tour management.
 *
 * Manages:
 * - Tour lifecycle (start, pause, resume, stop)
 * - Location monitoring and proximity updates
 * - Narration playback state
 * - User interactions during tour
 * - Background audio service
 */
@HiltViewModel
class TourViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioTourManager: AudioTourManager,
    private val locationService: LocationService,
    private val tourRepository: com.airoadtrip.domain.repository.TourRepository,
    private val navigationService: NavigationService,
    private val geofencingService: GeofencingService,
    private val routeAdherenceMonitor: RouteAdherenceMonitor
) : ViewModel() {

    private val _uiState = MutableStateFlow(TourUiState())
    val uiState: StateFlow<TourUiState> = _uiState.asStateFlow()

    private var currentTour: Tour? = null

    init {
        // Observe AudioTourManager state
        observeAudioTourManager()

        // Load and start the active tour
        loadAndStartActiveTour()
    }

    /**
     * Loads the active tour from the repository and starts it automatically.
     */
    private fun loadAndStartActiveTour() {
        viewModelScope.launch {
            try {
                // Get the active tour from repository
                tourRepository.getActiveTour().fold(
                    onSuccess = { tour ->
                        // Returning to a tour that is already running: reattach, don't restart
                        if (audioTourManager.activeTourId() == tour.id) {
                            currentTour = tour
                            _uiState.update {
                                it.copy(
                                    tourName = tour.name,
                                    totalDistance = tour.totalDistanceMiles ?: it.totalDistance,
                                    estimatedDuration = tour.estimatedDurationMinutes ?: it.estimatedDuration
                                )
                            }
                            return@fold
                        }

                        // Get current location
                        locationService.getCurrentLocation()?.let { location ->
                            // Start the tour
                            startTour(tour, location)
                        } ?: run {
                            _uiState.update {
                                it.copy(error = "Unable to get current location")
                            }
                        }
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(error = "No active tour found: ${error.message}")
                        }
                    }
                )
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(error = "Failed to load tour: ${e.message}")
                }
            }
        }
    }

    /**
     * Starts the tour with the given tour.
     */
    fun startTour(tour: Tour, currentLocation: Location) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            currentTour = tour

            try {
                // Calculate route for the tour
                calculateTourRoute(currentLocation, tour.pois)

                // Setup geofencing for automatic narration triggers
                setupGeofencing(tour.pois)

                // Create ActiveTour from Tour
                val activeTour = com.airoadtrip.domain.model.ActiveTour(
                    tourId = tour.id,
                    tourName = tour.name,
                    pois = tour.pois,
                    currentPOI = tour.pois.firstOrNull(),
                    currentPOIIndex = 0,
                    startLocation = currentLocation
                )

                // Prepare tour
                audioTourManager.prepareTour(activeTour).fold(
                    onSuccess = {
                        android.util.Log.d("TourViewModel", "Tour prepared successfully")
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = "Failed to prepare tour: ${error.message}"
                            )
                        }
                        return@launch
                    }
                )

                // Start monitoring
                audioTourManager.startMonitoring(tour.pois).fold(
                    onSuccess = {
                        android.util.Log.d("TourViewModel", "Monitoring started")
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = "Failed to start monitoring: ${error.message}"
                            )
                        }
                        return@launch
                    }
                )

                // Foreground service feeds GPS into the tour manager and keeps narration
                // running while the app is in the background
                TourAudioService.start(context, tour.name)

                // Seed proximity with the starting location so a POI we're already near
                // is narrated without waiting for the first GPS update
                audioTourManager.updateProximity(currentLocation, null)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        tourName = tour.name,
                        totalDistance = tour.totalDistanceMiles ?: 0.0,
                        estimatedDuration = tour.estimatedDurationMinutes ?: 0
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to start tour"
                    )
                }
            }
        }
    }

    /**
     * Calculates route for the entire tour.
     */
    private suspend fun calculateTourRoute(startLocation: Location, pois: List<com.airoadtrip.core.models.POI>) {
        try {
            val result = navigationService.getMultiStopRoute(
                from = startLocation,
                waypoints = pois
            )

            when (result) {
                is com.airoadtrip.core.utils.Result.Success -> {
                    val totalDistance = result.data.sumOf { it.routeInfo.distanceMiles }
                    val totalDuration = result.data.sumOf { it.routeInfo.durationSeconds }
                    val totalTrafficDelay = result.data.mapNotNull { it.routeInfo.trafficDelaySeconds }.sum()

                    _uiState.update {
                        it.copy(
                            routeSegments = result.data,
                            totalDistance = totalDistance,
                            estimatedDuration = (totalDuration / 60).toInt(),
                            trafficDelayMinutes = (totalTrafficDelay / 60).toInt()
                        )
                    }

                    android.util.Log.d("TourViewModel", "✅ Route calculated: $totalDistance miles, ${totalDuration/60} min")
                }
                is com.airoadtrip.core.utils.Result.Error -> {
                    android.util.Log.w("TourViewModel", "⚠️ Route calculation failed: ${result.exception.message}")
                }
                is com.airoadtrip.core.utils.Result.Loading -> {
                    // Skip loading state
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("TourViewModel", "Route calculation error", e)
        }
    }

    /**
     * Sets up geofencing for automatic POI narration triggers.
     */
    private suspend fun setupGeofencing(pois: List<com.airoadtrip.core.models.POI>) {
        try {
            val result = geofencingService.setupGeofencesForTour(pois)

            when (result) {
                is com.airoadtrip.core.utils.Result.Success -> {
                    _uiState.update { it.copy(geofencingActive = true) }
                    android.util.Log.d("TourViewModel", "✅ Geofencing setup complete")
                }
                is com.airoadtrip.core.utils.Result.Error -> {
                    android.util.Log.w("TourViewModel", "⚠️ Geofencing setup failed: ${result.exception.message}")
                }
                is com.airoadtrip.core.utils.Result.Loading -> {
                    // Skip loading state
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("TourViewModel", "Geofencing setup error", e)
        }
    }

    /**
     * Navigates to a specific POI using Google Maps.
     */
    fun navigateToPOI(poi: com.airoadtrip.core.models.POI) {
        viewModelScope.launch {
            val result = navigationService.navigateTo(poi)

            when (result) {
                is com.airoadtrip.core.utils.Result.Success -> {
                    android.util.Log.d("TourViewModel", "✅ Launched navigation to ${poi.name}")
                }
                is com.airoadtrip.core.utils.Result.Error -> {
                    _uiState.update {
                        it.copy(error = "Failed to launch navigation: ${result.exception.message}")
                    }
                }
                is com.airoadtrip.core.utils.Result.Loading -> {
                    // Skip loading state
                }
            }
        }
    }

    /**
     * Recalculates route from current location.
     */
    fun recalculateRoute() {
        viewModelScope.launch {
            val currentLoc = _uiState.value.currentLocation
            val pois = currentTour?.pois

            if (currentLoc != null && pois != null) {
                _uiState.update { it.copy(isLoading = true) }
                calculateTourRoute(currentLoc, pois)
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    /**
     * Observes AudioTourManager state changes.
     */
    private fun observeAudioTourManager() {
        viewModelScope.launch {
            audioTourManager.playbackState.collect { state ->
                _uiState.update { it.copy(playbackState = state) }
            }
        }

        viewModelScope.launch {
            audioTourManager.sessions.collect { sessions ->
                _uiState.update { it.copy(sessions = sessions) }
            }
        }

        viewModelScope.launch {
            audioTourManager.currentSessionIndex.collect { index ->
                _uiState.update { it.copy(currentSessionIndex = index) }
            }
        }

        viewModelScope.launch {
            audioTourManager.currentNarration.collect { narration ->
                _uiState.update { it.copy(currentNarration = narration) }
            }
        }

        viewModelScope.launch {
            audioTourManager.isMonitoring.collect { monitoring ->
                _uiState.update { it.copy(isMonitoring = monitoring) }
            }
        }

        viewModelScope.launch {
            audioTourManager.currentSpeedMph.collect { speed ->
                _uiState.update { it.copy(currentSpeed = speed) }
            }
        }

        viewModelScope.launch {
            audioTourManager.tourProgress.collect { progress ->
                _uiState.update { it.copy(tourProgress = progress) }
            }
        }

        viewModelScope.launch {
            audioTourManager.currentLocation.collect { location ->
                if (location == null) return@collect
                _uiState.update { it.copy(currentLocation = location) }
                updateRouteAdherence(location)
            }
        }
    }

    /**
     * Checks the driver's position against the planned route to the POI being approached.
     * Only reports deviation; the user decides whether to pay for a re-route.
     */
    private fun updateRouteAdherence(location: Location) {
        val state = _uiState.value
        val segments = state.routeSegments ?: return
        val targetPoiId = state.currentSession?.poiId
        val segment = segments.firstOrNull { it.toPOI.id == targetPoiId } ?: segments.firstOrNull() ?: return

        val status = routeAdherenceMonitor.checkRouteAdherence(location, segment.routeInfo)
        val etaSeconds = state.currentSession?.let { session ->
            val speed = state.currentSpeed?.takeIf { it > 1.0 } ?: return@let null
            (location.distanceTo(session.poi.location) / speed * 3600).toLong()
        }
        _uiState.update { it.copy(routeAdherenceStatus = status, etaToNextPOI = etaSeconds) }
    }

    /**
     * Pauses the tour.
     */
    fun pauseTour() {
        viewModelScope.launch {
            audioTourManager.pause()
        }
    }

    /**
     * Resumes the tour.
     */
    fun resumeTour() {
        viewModelScope.launch {
            audioTourManager.resume()
        }
    }

    /**
     * Skips the current narration.
     */
    fun skipNarration() {
        viewModelScope.launch {
            audioTourManager.skipNarration()
        }
    }

    /**
     * User response to "want to hear more?" prompt.
     */
    fun setUserWantsMore(wantsMore: Boolean) {
        viewModelScope.launch {
            audioTourManager.setUserWantsMore(wantsMore)
        }
    }

    /**
     * Stops the tour and cleans up.
     */
    fun stopTour() {
        viewModelScope.launch {
            // Records the run in history (completed or stopped early) and stops narration
            audioTourManager.stopTour()

            // Stop foreground service (which handles location monitoring)
            TourAudioService.stop(context)

            // Geofences outlive the app; remove them so they stop waking the device
            geofencingService.removeAllGeofences()
            tourRepository.clearActiveTour()

            _uiState.update { TourUiState() } // Reset to initial state
        }
    }

    /**
     * Clears error state.
     */
    fun clearError() {
        _uiState.update { it.copy(error = null, locationError = null) }
    }

    override fun onCleared() {
        super.onCleared()
        // Location monitoring is handled by TourAudioService
    }
}

/**
 * UI state for active tour screen.
 */
data class TourUiState(
    // Tour metadata
    val tourName: String? = null,
    val totalDistance: Double = 0.0,
    val estimatedDuration: Int = 0,

    // Navigation data
    val routeSegments: List<com.airoadtrip.domain.service.RouteSegment>? = null,
    val trafficDelayMinutes: Int = 0,
    val etaToNextPOI: Long? = null,
    val geofencingActive: Boolean = false,
    val routeAdherenceStatus: RouteAdherenceStatus? = null,

    // Playback state
    val playbackState: PlaybackState = PlaybackState.IDLE,
    val sessions: List<NarrationSession> = emptyList(),
    val currentSessionIndex: Int = 0,
    val currentNarration: Narration? = null,

    // Location tracking
    val currentLocation: Location? = null,
    val currentSpeed: Double? = null,
    val locationAccuracy: Double = 0.0,
    val isMonitoring: Boolean = false,
    val tourProgress: TourProgress = TourProgress(),

    // UI state
    val isLoading: Boolean = false,
    val error: String? = null,
    val locationError: String? = null
) {
    /**
     * Returns the current session if available.
     */
    val currentSession: NarrationSession?
        get() = sessions.getOrNull(currentSessionIndex)

    /**
     * Returns true if tour is active.
     */
    val isTourActive: Boolean
        get() = playbackState != PlaybackState.IDLE && playbackState != PlaybackState.COMPLETED

    /**
     * Returns true if narration is playing.
     */
    val isPlaying: Boolean
        get() = playbackState == PlaybackState.PLAYING

    /**
     * Returns true if tour is paused.
     */
    val isPaused: Boolean
        get() = playbackState == PlaybackState.PAUSED

    /**
     * Returns human-readable speed string.
     */
    fun formattedSpeed(): String {
        return currentSpeed?.let { "%.1f mph".format(it) } ?: "-- mph"
    }

    /**
     * Returns human-readable total distance string.
     */
    fun formattedTotalDistance(): String {
        return "%.1f miles".format(totalDistance)
    }

    /**
     * Returns human-readable estimated duration string.
     */
    fun formattedEstimatedDuration(): String {
        val hours = estimatedDuration / 60
        val minutes = estimatedDuration % 60
        return if (hours > 0) {
            "${hours}h ${minutes}m"
        } else {
            "${minutes}m"
        }
    }

    /**
     * Returns progress percentage (0-100).
     */
    val progressPercentage: Int
        get() = if (tourProgress.totalPois > 0) {
            (tourProgress.finishedPois * 100) / tourProgress.totalPois
        } else {
            0
        }

    /**
     * Returns true once every POI has been arrived at or driven past.
     */
    val isTourComplete: Boolean
        get() = tourProgress.isComplete || playbackState == PlaybackState.COMPLETED
}
