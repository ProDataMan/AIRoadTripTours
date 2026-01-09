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
import com.airoadtrip.domain.service.AudioPlaybackManager
import com.airoadtrip.domain.service.LocationService
import com.airoadtrip.domain.usecase.MonitorProximityUseCase
import com.airoadtrip.domain.model.ProximityMonitoringResult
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
    private val audioPlaybackManager: AudioPlaybackManager,
    private val locationService: LocationService,
    private val monitorProximityUseCase: MonitorProximityUseCase,
    private val tourRepository: com.airoadtrip.domain.repository.TourRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TourUiState())
    val uiState: StateFlow<TourUiState> = _uiState.asStateFlow()

    private var proximityMonitoringJob: Job? = null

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

            try {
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

                // Start foreground service for background audio
                TourAudioService.start(context, tour.name)

                // Start proximity monitoring
                startProximityMonitoring()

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
     * Starts proximity monitoring for location updates.
     */
    private fun startProximityMonitoring() {
        proximityMonitoringJob?.cancel()

        proximityMonitoringJob = locationService.getLocationUpdates(intervalMillis = 1000L)
            .onEach { update ->
                _uiState.update {
                    it.copy(
                        currentLocation = update.location,
                        currentSpeed = update.speedMph,
                        locationAccuracy = update.accuracy,
                        locationError = null
                    )
                }

                // Update audio tour manager with new location
                audioTourManager.updateLocation(update.location)
            }
            .catch { error ->
                _uiState.update {
                    it.copy(locationError = error.message ?: "Location monitoring failed")
                }
            }
            .launchIn(viewModelScope)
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
            proximityMonitoringJob?.cancel()
            locationService.stopLocationUpdates()
            audioPlaybackManager.shutdown()
            audioTourManager.stopTour()

            // Stop foreground service
            TourAudioService.stop(context)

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
        proximityMonitoringJob?.cancel()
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
        get() = if (sessions.isNotEmpty()) {
            ((currentSessionIndex.toFloat() / sessions.size) * 100).toInt()
        } else {
            0
        }
}
