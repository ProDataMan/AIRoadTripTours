package com.airoadtrip.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.core.models.TemperatureUnit
import com.airoadtrip.core.models.UserProfile
import com.airoadtrip.domain.preferences.PreferencesManager
import com.airoadtrip.domain.repository.UserProfileRepository
import com.airoadtrip.domain.usecase.NarratorStyle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
        save {
            preferencesManager.setUserName(name.ifBlank { null })
        }
    }

    fun setUserInterests(interests: List<String>) {
        save {
            preferencesManager.setUserInterests(interests)
        }
    }

    fun setNarratorStyle(style: NarratorStyle) {
        save {
            preferencesManager.setNarratorStyle(style)
        }
    }

    fun setAutoPlayNarrations(enabled: Boolean) {
        save {
            preferencesManager.setAutoPlayNarrations(enabled)
        }
    }

    fun setAudioVolume(volume: Float) {
        save {
            preferencesManager.setAudioVolume(volume)
        }
    }

    fun setEnableProximityAlerts(enabled: Boolean) {
        save {
            preferencesManager.setEnableProximityAlerts(enabled)
        }
    }

    fun setProximityRadiusMiles(radius: Double) {
        save {
            preferencesManager.setProximityRadiusMiles(radius)
        }
    }

    fun setSearchRadiusMiles(radius: Double) {
        save {
            preferencesManager.setSearchRadiusMiles(radius)
        }
    }

    fun setShowIntroductionSequence(show: Boolean) {
        save {
            preferencesManager.setShowIntroductionSequence(show)
        }
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        save {
            preferencesManager.setTemperatureUnit(unit)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        save {
            preferencesManager.setDarkMode(enabled)
        }
    }

    fun setLocationEnabled(enabled: Boolean) {
        save {
            preferencesManager.setLocationEnabled(enabled)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        save {
            preferencesManager.setNotificationsEnabled(enabled)
        }
    }

    fun setEnableVoiceCommands(enabled: Boolean) {
        save {
            preferencesManager.setEnableVoiceCommands(enabled)
        }
    }

    /** Finishes the write even if the screen closes first, which cancels [viewModelScope]. */
    private fun save(write: suspend () -> Unit) {
        viewModelScope.launch {
            withContext(NonCancellable) { write() }
        }
    }
}
