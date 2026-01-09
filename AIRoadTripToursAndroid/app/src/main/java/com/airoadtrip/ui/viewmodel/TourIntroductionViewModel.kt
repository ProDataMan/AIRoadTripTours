package com.airoadtrip.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.core.error.AppError
import com.airoadtrip.core.error.toAppError
import com.airoadtrip.core.models.POI
import com.airoadtrip.domain.service.AudioPlaybackManager
import com.airoadtrip.domain.usecase.GenerateTourIntroductionUseCase
import com.airoadtrip.domain.model.POIIntroNarration
import com.airoadtrip.domain.model.TourIntroduction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for tour introduction sequence.
 *
 * Manages:
 * - Generating introduction narrations
 * - Coordinating map animations with audio
 * - Step progression through POIs
 * - Audio playback during introduction
 */
@HiltViewModel
class TourIntroductionViewModel @Inject constructor(
    private val generateTourIntroductionUseCase: GenerateTourIntroductionUseCase,
    private val audioPlaybackManager: AudioPlaybackManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(TourIntroductionUiState())
    val uiState: StateFlow<TourIntroductionUiState> = _uiState.asStateFlow()

    private val audioScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    /**
     * Initializes the tour introduction with narrations.
     */
    fun initializeIntroduction(tour: com.airoadtrip.core.models.Tour) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            // Generate introduction narrations
            generateTourIntroductionUseCase(tour).fold(
                onSuccess = { introduction ->
                    _uiState.update {
                        it.copy(
                            introduction = introduction,
                            currentStep = 0,
                            isLoading = false,
                            error = null
                        )
                    }

                    // Start with welcome narration
                    playWelcomeNarration(introduction)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = error.toAppError()
                        )
                    }
                }
            )
        }
    }

    /**
     * Advances to the next step in the introduction.
     */
    fun nextStep() {
        val currentIntro = _uiState.value.introduction ?: return
        val nextStep = _uiState.value.currentStep + 1

        when {
            nextStep <= currentIntro.poiNarrations.size -> {
                // Move to next POI
                val poiNarration = currentIntro.poiNarrations[nextStep - 1]
                _uiState.update {
                    it.copy(
                        currentStep = nextStep,
                        activeNarration = poiNarration
                    )
                }

                // Play narration for this POI
                playPOINarration(poiNarration)
            }

            nextStep == currentIntro.poiNarrations.size + 1 -> {
                // Move to closing narration
                _uiState.update {
                    it.copy(
                        currentStep = nextStep,
                        activeNarration = null
                    )
                }

                // Play closing narration with auto-advance
                currentIntro.closingNarration?.let { closing ->
                    audioPlaybackManager.playNarration(closing, audioScope) {
                        // Automatically advance to complete state
                        nextStep()
                    }
                }
            }

            else -> {
                // Introduction complete
                _uiState.update {
                    it.copy(
                        currentStep = nextStep,
                        activeNarration = null,
                        isComplete = true
                    )
                }
                stopAudio()
            }
        }
    }

    /**
     * Plays the welcome narration.
     */
    private fun playWelcomeNarration(introduction: TourIntroduction) {
        audioPlaybackManager.playNarration(introduction.welcomeNarration, audioScope) {
            // Automatically advance to first POI when welcome narration completes
            nextStep()
        }
    }

    /**
     * Plays narration for a POI.
     */
    private fun playPOINarration(poiNarration: POIIntroNarration) {
        audioPlaybackManager.playNarration(poiNarration.narration, audioScope) {
            // Automatically advance to next step when POI narration completes
            nextStep()
        }
    }

    /**
     * Stops audio playback and cleans up.
     */
    private fun stopAudio() {
        audioPlaybackManager.stopPlayback()
    }

    /**
     * Cancels the introduction and cleans up resources.
     */
    fun cancel() {
        stopAudio()
    }

    override fun onCleared() {
        super.onCleared()
        stopAudio()
    }
}

/**
 * UI state for tour introduction screen.
 */
data class TourIntroductionUiState(
    val introduction: TourIntroduction? = null,
    val currentStep: Int = 0, // 0 = welcome, 1+ = POI index
    val activeNarration: POIIntroNarration? = null,
    val isLoading: Boolean = false,
    val error: AppError? = null,
    val isComplete: Boolean = false
)
