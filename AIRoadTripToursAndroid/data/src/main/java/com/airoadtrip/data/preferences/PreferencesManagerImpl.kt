package com.airoadtrip.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.airoadtrip.core.models.TemperatureUnit
import com.airoadtrip.domain.preferences.PreferencesManager
import com.airoadtrip.domain.preferences.PreferencesManager.UserPreferences
import com.airoadtrip.domain.usecase.NarratorStyle
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DataStore-backed implementation of PreferencesManager.
 * Persists user preferences to local storage.
 */
@Singleton
class PreferencesManagerImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : PreferencesManager {

    private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

    override val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            userName = prefs[Keys.USER_NAME],
            userInterests = prefs[Keys.USER_INTERESTS]?.toList() ?: emptyList(),
            narratorStyle = prefs[Keys.NARRATOR_STYLE]?.let {
                try { NarratorStyle.valueOf(it) } catch (e: IllegalArgumentException) { NarratorStyle.EDUCATIONAL }
            } ?: NarratorStyle.EDUCATIONAL,
            autoPlayNarrations = prefs[Keys.AUTO_PLAY_NARRATIONS] ?: true,
            audioVolume = prefs[Keys.AUDIO_VOLUME] ?: 0.8f,
            enableProximityAlerts = prefs[Keys.ENABLE_PROXIMITY_ALERTS] ?: true,
            proximityRadiusMiles = prefs[Keys.PROXIMITY_RADIUS_MILES] ?: 3.0,
            searchRadiusMiles = prefs[Keys.SEARCH_RADIUS_MILES] ?: 10.0,
            showIntroductionSequence = prefs[Keys.SHOW_INTRODUCTION_SEQUENCE] ?: true,
            temperatureUnit = prefs[Keys.TEMPERATURE_UNIT]?.let {
                try { TemperatureUnit.valueOf(it) } catch (e: IllegalArgumentException) { TemperatureUnit.FAHRENHEIT }
            } ?: TemperatureUnit.FAHRENHEIT,
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            locationEnabled = prefs[Keys.LOCATION_ENABLED] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            enableVoiceCommands = prefs[Keys.ENABLE_VOICE_COMMANDS] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    override val userPreferencesFlow: Flow<UserPreferences> = preferences

    override suspend fun updatePreferences(update: (UserPreferences) -> UserPreferences) {
        context.dataStore.edit { prefs ->
            val current = UserPreferences(
                userName = prefs[Keys.USER_NAME],
                userInterests = prefs[Keys.USER_INTERESTS]?.toList() ?: emptyList(),
                narratorStyle = prefs[Keys.NARRATOR_STYLE]?.let {
                    try { NarratorStyle.valueOf(it) } catch (e: IllegalArgumentException) { NarratorStyle.EDUCATIONAL }
                } ?: NarratorStyle.EDUCATIONAL,
                autoPlayNarrations = prefs[Keys.AUTO_PLAY_NARRATIONS] ?: true,
                audioVolume = prefs[Keys.AUDIO_VOLUME] ?: 0.8f,
                enableProximityAlerts = prefs[Keys.ENABLE_PROXIMITY_ALERTS] ?: true,
                proximityRadiusMiles = prefs[Keys.PROXIMITY_RADIUS_MILES] ?: 3.0,
                searchRadiusMiles = prefs[Keys.SEARCH_RADIUS_MILES] ?: 10.0,
                showIntroductionSequence = prefs[Keys.SHOW_INTRODUCTION_SEQUENCE] ?: true,
                temperatureUnit = prefs[Keys.TEMPERATURE_UNIT]?.let {
                    try { TemperatureUnit.valueOf(it) } catch (e: IllegalArgumentException) { TemperatureUnit.FAHRENHEIT }
                } ?: TemperatureUnit.FAHRENHEIT,
                darkMode = prefs[Keys.DARK_MODE] ?: false,
                locationEnabled = prefs[Keys.LOCATION_ENABLED] ?: true,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                enableVoiceCommands = prefs[Keys.ENABLE_VOICE_COMMANDS] ?: false,
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
            )

            val updated = update(current)

            // Update all preferences
            updated.userName?.let { prefs[Keys.USER_NAME] = it } ?: prefs.remove(Keys.USER_NAME)
            prefs[Keys.USER_INTERESTS] = updated.userInterests.toSet()
            prefs[Keys.NARRATOR_STYLE] = updated.narratorStyle.name
            prefs[Keys.AUTO_PLAY_NARRATIONS] = updated.autoPlayNarrations
            prefs[Keys.AUDIO_VOLUME] = updated.audioVolume
            prefs[Keys.ENABLE_PROXIMITY_ALERTS] = updated.enableProximityAlerts
            prefs[Keys.PROXIMITY_RADIUS_MILES] = updated.proximityRadiusMiles
            prefs[Keys.SEARCH_RADIUS_MILES] = updated.searchRadiusMiles
            prefs[Keys.SHOW_INTRODUCTION_SEQUENCE] = updated.showIntroductionSequence
            prefs[Keys.TEMPERATURE_UNIT] = updated.temperatureUnit.name
            prefs[Keys.DARK_MODE] = updated.darkMode
            prefs[Keys.LOCATION_ENABLED] = updated.locationEnabled
            prefs[Keys.NOTIFICATIONS_ENABLED] = updated.notificationsEnabled
            prefs[Keys.ENABLE_VOICE_COMMANDS] = updated.enableVoiceCommands
            prefs[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
        }
    }

    override suspend fun getPreferences(): UserPreferences {
        return context.dataStore.data.map { prefs ->
            UserPreferences(
                userName = prefs[Keys.USER_NAME],
                userInterests = prefs[Keys.USER_INTERESTS]?.toList() ?: emptyList(),
                narratorStyle = prefs[Keys.NARRATOR_STYLE]?.let {
                    try { NarratorStyle.valueOf(it) } catch (e: IllegalArgumentException) { NarratorStyle.EDUCATIONAL }
                } ?: NarratorStyle.EDUCATIONAL,
                autoPlayNarrations = prefs[Keys.AUTO_PLAY_NARRATIONS] ?: true,
                audioVolume = prefs[Keys.AUDIO_VOLUME] ?: 0.8f,
                enableProximityAlerts = prefs[Keys.ENABLE_PROXIMITY_ALERTS] ?: true,
                proximityRadiusMiles = prefs[Keys.PROXIMITY_RADIUS_MILES] ?: 3.0,
                searchRadiusMiles = prefs[Keys.SEARCH_RADIUS_MILES] ?: 10.0,
                showIntroductionSequence = prefs[Keys.SHOW_INTRODUCTION_SEQUENCE] ?: true,
                temperatureUnit = prefs[Keys.TEMPERATURE_UNIT]?.let {
                    try { TemperatureUnit.valueOf(it) } catch (e: IllegalArgumentException) { TemperatureUnit.FAHRENHEIT }
                } ?: TemperatureUnit.FAHRENHEIT,
                darkMode = prefs[Keys.DARK_MODE] ?: false,
                locationEnabled = prefs[Keys.LOCATION_ENABLED] ?: true,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                enableVoiceCommands = prefs[Keys.ENABLE_VOICE_COMMANDS] ?: false,
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
            )
        }.first()
    }

    override suspend fun setUserName(name: String?) {
        context.dataStore.edit { prefs ->
            if (name != null) {
                prefs[Keys.USER_NAME] = name
            } else {
                prefs.remove(Keys.USER_NAME)
            }
        }
    }

    override suspend fun setUserInterests(interests: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_INTERESTS] = interests.toSet()
        }
    }

    override suspend fun setNarratorStyle(style: NarratorStyle) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NARRATOR_STYLE] = style.name
        }
    }

    override suspend fun setAutoPlayNarrations(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_PLAY_NARRATIONS] = enabled
        }
    }

    override suspend fun setAudioVolume(volume: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUDIO_VOLUME] = volume
        }
    }

    override suspend fun setEnableProximityAlerts(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ENABLE_PROXIMITY_ALERTS] = enabled
        }
    }

    override suspend fun setProximityRadiusMiles(radius: Double) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PROXIMITY_RADIUS_MILES] = radius
        }
    }

    override suspend fun setSearchRadiusMiles(radius: Double) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SEARCH_RADIUS_MILES] = radius
        }
    }

    override suspend fun setShowIntroductionSequence(show: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_INTRODUCTION_SEQUENCE] = show
        }
    }

    override suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TEMPERATURE_UNIT] = unit.name
        }
    }

    override suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = enabled
        }
    }

    override suspend fun setLocationEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LOCATION_ENABLED] = enabled
        }
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    override suspend fun setEnableVoiceCommands(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ENABLE_VOICE_COMMANDS] = enabled
        }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_INTERESTS = stringSetPreferencesKey("user_interests")
        val NARRATOR_STYLE = stringPreferencesKey("narrator_style")
        val AUTO_PLAY_NARRATIONS = booleanPreferencesKey("auto_play_narrations")
        val AUDIO_VOLUME = floatPreferencesKey("audio_volume")
        val ENABLE_PROXIMITY_ALERTS = booleanPreferencesKey("enable_proximity_alerts")
        val PROXIMITY_RADIUS_MILES = doublePreferencesKey("proximity_radius_miles")
        val SEARCH_RADIUS_MILES = doublePreferencesKey("search_radius_miles")
        val SHOW_INTRODUCTION_SEQUENCE = booleanPreferencesKey("show_introduction_sequence")
        val TEMPERATURE_UNIT = stringPreferencesKey("temperature_unit")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val LOCATION_ENABLED = booleanPreferencesKey("location_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val ENABLE_VOICE_COMMANDS = booleanPreferencesKey("enable_voice_commands")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}
