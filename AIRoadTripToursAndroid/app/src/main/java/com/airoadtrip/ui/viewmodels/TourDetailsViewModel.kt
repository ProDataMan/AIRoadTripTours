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
 * ViewModel for tour details screen.
 */
@HiltViewModel
class TourDetailsViewModel @Inject constructor(
    private val tourRepository: TourRepository
) : ViewModel() {

    private val _tour = MutableStateFlow<Tour?>(null)
    val tour: StateFlow<Tour?> = _tour.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /**
     * Loads tour by ID from the repository.
     */
    fun loadTour(tourId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                tourRepository.getSavedTours().fold(
                    onSuccess = { tours ->
                        _tour.value = tours.find { it.id == tourId }
                    },
                    onFailure = {
                        _tour.value = null
                    }
                )
            } catch (e: Exception) {
                _tour.value = null
            } finally {
                _isLoading.value = false
            }
        }
    }
}
