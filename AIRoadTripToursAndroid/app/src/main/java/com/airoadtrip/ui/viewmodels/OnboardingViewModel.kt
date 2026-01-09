package com.airoadtrip.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.domain.preferences.PreferencesManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the onboarding flow.
 *
 * Manages user interest selection and onboarding completion.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    private val _selectedInterests = MutableStateFlow<Set<String>>(emptySet())
    val selectedInterests: StateFlow<Set<String>> = _selectedInterests.asStateFlow()

    /**
     * Toggles selection of an interest.
     */
    fun toggleInterest(interest: String) {
        _selectedInterests.value = if (_selectedInterests.value.contains(interest)) {
            _selectedInterests.value - interest
        } else {
            _selectedInterests.value + interest
        }
    }

    /**
     * Completes the onboarding flow and saves preferences.
     */
    fun completeOnboarding() {
        viewModelScope.launch {
            // Save selected interests
            if (_selectedInterests.value.isNotEmpty()) {
                preferencesManager.setUserInterests(_selectedInterests.value.toList())
            }

            // Mark onboarding as completed
            preferencesManager.setOnboardingCompleted(true)
        }
    }
}
