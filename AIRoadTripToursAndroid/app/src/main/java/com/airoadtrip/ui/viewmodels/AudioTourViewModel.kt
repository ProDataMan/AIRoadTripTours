package com.airoadtrip.ui.viewmodels

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.model.AudioNarrationSession
import com.airoadtrip.domain.model.AudioTourState
import com.airoadtrip.domain.model.PlaybackState
import com.airoadtrip.domain.repository.TourRepository
import com.airoadtrip.domain.service.AudioTourService
import com.airoadtrip.domain.service.CachedNarrationService
import com.airoadtrip.service.AudioTourForegroundService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for Audio Tour screen.
 * Manages audio tour playback, session navigation, and UI state.
 */
@HiltViewModel
class AudioTourViewModel @Inject constructor(
    private val audioTourService: AudioTourService,
    private val tourRepository: TourRepository,
    private val narrationService: CachedNarrationService,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private var loadedTourId: String? = null

    companion object {
        private const val TAG = "AudioTourViewModel"
    }

    // Audio tour state from service
    val tourState: StateFlow<AudioTourState> = audioTourService.tourState
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AudioTourState()
        )

    // UI-specific state
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _showSpeedDialog = MutableStateFlow(false)
    val showSpeedDialog: StateFlow<Boolean> = _showSpeedDialog.asStateFlow()

    // Computed UI properties
    val currentSession: StateFlow<AudioNarrationSession?> = tourState
        .map { it.getCurrentSession() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val completionPercentage: StateFlow<Int> = tourState
        .map { it.getCompletionPercentage() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val hasNextSession: StateFlow<Boolean> = tourState
        .map { it.hasMoreSessions() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val hasPreviousSession: StateFlow<Boolean> = tourState
        .map { it.currentSessionIndex > 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isPlaying: StateFlow<Boolean> = tourState
        .map { it.playbackState == PlaybackState.PLAYING }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isPaused: StateFlow<Boolean> = tourState
        .map { it.playbackState == PlaybackState.PAUSED }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isTourReady: StateFlow<Boolean> = tourState
        .map {
            it.playbackState != PlaybackState.IDLE &&
            it.playbackState != PlaybackState.ERROR
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /**
     * Loads a saved tour and prepares it for listening (no-op if already loaded).
     */
    fun loadTour(tourId: String) {
        if (loadedTourId == tourId && tourState.value.playbackState != PlaybackState.IDLE) return
        viewModelScope.launch {
            _isLoading.value = true
            val tour = (tourRepository.getSavedTours() as? Result.Success)?.data?.firstOrNull { it.id == tourId }
                ?: (tourRepository.getActiveTour() as? Result.Success)?.data?.takeIf { it.id == tourId }
            if (tour == null) {
                _error.value = "Tour not found"
                _isLoading.value = false
                return@launch
            }
            loadedTourId = tourId
            prepareTourFromPOIs(tour.pois)
        }
    }

    /**
     * Prepares an audio tour from a list of POIs.
     *
     * @param pois List of POIs to create tour from
     * @param enableLocationTriggers Whether to enable location-based automatic playback
     */
    fun prepareTourFromPOIs(pois: List<POI>, enableLocationTriggers: Boolean = false) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null

                if (pois.isEmpty()) {
                    _error.value = "No POIs selected for tour"
                    return@launch
                }

                Log.d(TAG, "Preparing tour from ${pois.size} POIs")

                // Same cached narrations used by the driving tour: each POI is generated
                // at most once, then reused here for free
                val sessions = pois.mapIndexed { index, poi ->
                    val narration = (narrationService.getNarration(poi) as? Result.Success)?.data
                        ?: narrationService.localNarration(poi)
                    AudioNarrationSession(
                        poiId = poi.id,
                        poiName = poi.name,
                        title = "Stop ${index + 1}: ${poi.name}",
                        introText = narration.summaryText,
                        detailText = narration.detailText,
                        durationSeconds = estimateDuration("${narration.summaryText} ${narration.detailText}"),
                        hasBeenPlayed = false
                    )
                }

                val success = audioTourService.prepareTour(sessions, enableLocationTriggers)

                if (!success) {
                    _error.value = "Failed to prepare tour"
                } else {
                    Log.d(TAG, "Tour prepared successfully")
                    // Start foreground service to enable background playback
                    AudioTourForegroundService.start(context)
                }

            } catch (e: Exception) {
                Log.e(TAG, "Error preparing tour", e)
                _error.value = "Error: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Starts or resumes playback.
     */
    fun play() {
        viewModelScope.launch {
            try {
                audioTourService.play()
            } catch (e: Exception) {
                Log.e(TAG, "Error playing tour", e)
                _error.value = "Playback error: ${e.message}"
            }
        }
    }

    /**
     * Pauses playback.
     */
    fun pause() {
        viewModelScope.launch {
            try {
                audioTourService.pause()
            } catch (e: Exception) {
                Log.e(TAG, "Error pausing tour", e)
                _error.value = "Pause error: ${e.message}"
            }
        }
    }

    /**
     * Toggles between play and pause.
     */
    fun togglePlayPause() {
        if (isPlaying.value) {
            pause()
        } else {
            play()
        }
    }

    /**
     * Stops the tour completely.
     */
    fun stop() {
        viewModelScope.launch {
            try {
                audioTourService.stop()
                // Stop foreground service
                AudioTourForegroundService.stop(context)
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping tour", e)
                _error.value = "Stop error: ${e.message}"
            }
        }
    }

    /**
     * Skips to the next POI narration.
     */
    fun skipToNext() {
        viewModelScope.launch {
            try {
                val success = audioTourService.skipToNext()
                if (!success) {
                    _error.value = "No next session available"
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error skipping to next", e)
                _error.value = "Skip error: ${e.message}"
            }
        }
    }

    /**
     * Skips to the previous POI narration.
     */
    fun skipToPrevious() {
        viewModelScope.launch {
            try {
                val success = audioTourService.skipToPrevious()
                if (!success) {
                    _error.value = "Already at first session"
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error skipping to previous", e)
                _error.value = "Skip error: ${e.message}"
            }
        }
    }

    /**
     * Jumps to a specific session by index.
     */
    fun jumpToSession(index: Int) {
        viewModelScope.launch {
            try {
                val success = audioTourService.jumpToSession(index)
                if (!success) {
                    _error.value = "Invalid session index"
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error jumping to session", e)
                _error.value = "Jump error: ${e.message}"
            }
        }
    }

    /**
     * Sets the playback speed.
     *
     * @param speed Speed multiplier (0.5 = half speed, 1.0 = normal, 2.0 = double speed)
     */
    fun setPlaybackSpeed(speed: Float) {
        viewModelScope.launch {
            try {
                val clampedSpeed = speed.coerceIn(0.5f, 2.0f)
                _playbackSpeed.value = clampedSpeed
                audioTourService.setPlaybackSpeed(clampedSpeed)
                Log.d(TAG, "Playback speed set to $clampedSpeed")
            } catch (e: Exception) {
                Log.e(TAG, "Error setting playback speed", e)
                _error.value = "Speed error: ${e.message}"
            }
        }
    }

    /**
     * Shows the speed adjustment dialog.
     */
    fun showSpeedDialog() {
        _showSpeedDialog.value = true
    }

    /**
     * Hides the speed adjustment dialog.
     */
    fun hideSpeedDialog() {
        _showSpeedDialog.value = false
    }

    /**
     * Clears the current error message.
     */
    fun clearError() {
        _error.value = null
    }

    override fun onCleared() {
        super.onCleared()
        // Stop foreground service when ViewModel is cleared
        AudioTourForegroundService.stop(context)
        Log.d(TAG, "AudioTourViewModel cleared")
    }

    // Private helper methods

    private fun estimateDuration(text: String): Int {
        // Average speaking rate: 150 words per minute
        val wordCount = text.split("\\s+".toRegex()).size
        return (wordCount / 150.0 * 60).toInt() // seconds
    }
}
