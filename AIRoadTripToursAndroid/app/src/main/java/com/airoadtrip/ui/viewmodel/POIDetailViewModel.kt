package com.airoadtrip.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.core.error.AppError
import com.airoadtrip.core.error.toAppError
import com.airoadtrip.domain.usecase.GetPOIDetailUseCase
import com.airoadtrip.domain.model.POIDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for POI detail screen.
 *
 * Manages:
 * - Loading POI details
 * - Displaying comprehensive POI information
 * - Adding POI to tour
 * - Error handling
 */
@HiltViewModel
class POIDetailViewModel @Inject constructor(
    private val getPOIDetailUseCase: GetPOIDetailUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(POIDetailUiState())
    val uiState: StateFlow<POIDetailUiState> = _uiState.asStateFlow()

    /**
     * Loads POI details.
     */
    fun loadPOIDetail(poiId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            getPOIDetailUseCase(poiId).fold(
                onSuccess = { poi ->
                    // Convert POI to POIDetail
                    val detail = POIDetail(
                        poi = poi,
                        facts = emptyList(),  // TODO: Load facts from repository
                        narration = null,
                        teaser = null
                    )
                    _uiState.update {
                        it.copy(
                            poiDetail = detail,
                            isLoading = false,
                            error = null
                        )
                    }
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
     * Retries loading POI details after an error.
     */
    fun retry(poiId: String) {
        loadPOIDetail(poiId)
    }

    /**
     * Adds this POI to the current tour.
     */
    fun addToTour() {
        val detail = _uiState.value.poiDetail ?: return

        viewModelScope.launch {
            // TODO: Implement add to tour functionality
            // This will need to interact with DiscoverViewModel or a shared tour state
            _uiState.update { it.copy(addedToTour = true) }
        }
    }

    /**
     * Dismisses the "added to tour" message.
     */
    fun dismissAddedMessage() {
        _uiState.update { it.copy(addedToTour = false) }
    }
}

/**
 * UI state for POI detail screen.
 */
data class POIDetailUiState(
    val poiDetail: POIDetail? = null,
    val isLoading: Boolean = false,
    val error: AppError? = null,
    val addedToTour: Boolean = false
)
