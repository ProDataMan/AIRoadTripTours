package com.airoadtrip.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.core.models.TemperatureUnit
import com.airoadtrip.core.models.UserProfile
import com.airoadtrip.domain.preferences.PreferencesManager
import com.airoadtrip.domain.repository.UserProfileRepository
import com.airoadtrip.domain.usecase.NarratorStyle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the settings screen.
 *
 * Manages user preferences and settings updates.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesManager: PreferencesManager,
    private val userProfileRepository: UserProfileRepository
) : ViewModel() {

    val userPreferences: StateFlow<PreferencesManager.UserPreferences> =
        preferencesManager.userPreferencesFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = PreferencesManager.UserPreferences()
        )

    val userProfile: StateFlow<UserProfile?> =
        userProfileRepository.profileFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun setUserName(name: String) {
        viewModelScope.launch {
            preferencesManager.setUserName(name.ifBlank { null })
        }
    }

    fun setUserInterests(interests: List<String>) {
        viewModelScope.launch {
            preferencesManager.setUserInterests(interests)
        }
    }

    fun setNarratorStyle(style: NarratorStyle) {
        viewModelScope.launch {
            preferencesManager.setNarratorStyle(style)
        }
    }

    fun setAutoPlayNarrations(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setAutoPlayNarrations(enabled)
        }
    }

    fun setAudioVolume(volume: Float) {
        viewModelScope.launch {
            preferencesManager.setAudioVolume(volume)
        }
    }

    fun setEnableProximityAlerts(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setEnableProximityAlerts(enabled)
        }
    }

    fun setProximityRadiusMiles(radius: Double) {
        viewModelScope.launch {
            preferencesManager.setProximityRadiusMiles(radius)
        }
    }

    fun setSearchRadiusMiles(radius: Double) {
        viewModelScope.launch {
            preferencesManager.setSearchRadiusMiles(radius)
        }
    }

    fun setShowIntroductionSequence(show: Boolean) {
        viewModelScope.launch {
            preferencesManager.setShowIntroductionSequence(show)
        }
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        viewModelScope.launch {
            preferencesManager.setTemperatureUnit(unit)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setDarkMode(enabled)
        }
    }

    fun setLocationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setLocationEnabled(enabled)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setNotificationsEnabled(enabled)
        }
    }

    fun setEnableVoiceCommands(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setEnableVoiceCommands(enabled)
        }
    }
}
