package com.airoadtrip.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.core.models.Tour
import com.airoadtrip.domain.repository.TourRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for tour history screen.
 *
 * Manages saved tours and tour replay functionality.
 */
@HiltViewModel
class TourHistoryViewModel @Inject constructor(
    private val tourRepository: TourRepository
) : ViewModel() {

    private val _tourHistory = MutableStateFlow<List<Tour>>(emptyList())
    val tourHistory: StateFlow<List<Tour>> = _tourHistory.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        loadTourHistory()
    }

    /**
     * Loads tour history from storage.
     */
    fun loadTourHistory() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                tourRepository.getSavedTours().fold(
                    onSuccess = { tours ->
                        _tourHistory.value = tours
                    },
                    onFailure = {
                        _tourHistory.value = emptyList()
                    }
                )
            } catch (e: Exception) {
                _tourHistory.value = emptyList()
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Refreshes tour history.
     */
    fun refreshHistory() {
        loadTourHistory()
    }

    /**
     * Deletes a tour from history.
     */
    fun deleteTour(tourId: String) {
        viewModelScope.launch {
            try {
                tourRepository.deleteTour(tourId)
                _tourHistory.value = _tourHistory.value.filter { it.id != tourId }
            } catch (e: Exception) {
                // Handle error
            }
        }
    }
}
