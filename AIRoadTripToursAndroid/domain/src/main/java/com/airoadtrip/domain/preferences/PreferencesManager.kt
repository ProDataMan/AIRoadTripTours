package com.airoadtrip.domain.preferences

import com.airoadtrip.core.models.TemperatureUnit
import com.airoadtrip.domain.usecase.NarratorStyle
import kotlinx.coroutines.flow.Flow

/**
 * Manages user preferences.
 */
interface PreferencesManager {

    val preferences: Flow<UserPreferences>
    val userPreferencesFlow: Flow<UserPreferences>

    suspend fun updatePreferences(update: (UserPreferences) -> UserPreferences)

    suspend fun getPreferences(): UserPreferences

    // Individual setter methods for app compatibility
    suspend fun setUserName(name: String?)

    suspend fun setUserInterests(interests: List<String>)

    suspend fun setNarratorStyle(style: NarratorStyle)

    suspend fun setAutoPlayNarrations(enabled: Boolean)

    suspend fun setAudioVolume(volume: Float)

    suspend fun setEnableProximityAlerts(enabled: Boolean)

    suspend fun setProximityRadiusMiles(radius: Double)

    suspend fun setSearchRadiusMiles(radius: Double)

    suspend fun setShowIntroductionSequence(show: Boolean)

    suspend fun setTemperatureUnit(unit: TemperatureUnit)

    suspend fun setDarkMode(enabled: Boolean)

    suspend fun setLocationEnabled(enabled: Boolean)

    suspend fun setNotificationsEnabled(enabled: Boolean)

    suspend fun setEnableVoiceCommands(enabled: Boolean)

    suspend fun setOnboardingCompleted(completed: Boolean)

    // User preferences data class
    data class UserPreferences(
        val userName: String? = null,
        val userInterests: List<String> = emptyList(),
        val narratorStyle: NarratorStyle = NarratorStyle.EDUCATIONAL,
        val autoPlayNarrations: Boolean = true,
        val audioVolume: Float = 0.8f,
        val enableProximityAlerts: Boolean = true,
        val proximityRadiusMiles: Double = 3.0,
        val searchRadiusMiles: Double = 10.0,
        val showIntroductionSequence: Boolean = true,
        val temperatureUnit: TemperatureUnit = TemperatureUnit.FAHRENHEIT,
        val darkMode: Boolean = false,
        val locationEnabled: Boolean = true,
        val notificationsEnabled: Boolean = true,
        val enableVoiceCommands: Boolean = false,
        val onboardingCompleted: Boolean = false
    ) {
        // Aliases for backward compatibility
        val isDarkMode: Boolean get() = darkMode
        val isLocationEnabled: Boolean get() = locationEnabled
        val hasCompletedOnboarding: Boolean get() = onboardingCompleted

        companion object {
            val AVAILABLE_INTERESTS = listOf(
                "History",
                "Nature",
                "Architecture",
                "Food & Dining",
                "Art & Museums",
                "Science & Technology",
                "Sports",
                "Music",
                "Shopping",
                "Nightlife",
                "Parks & Recreation",
                "Family Activities",
                "Photography",
                "Local Culture",
                "Adventure"
            )
        }
    }
}
