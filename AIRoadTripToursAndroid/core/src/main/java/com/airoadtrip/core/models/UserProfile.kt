package com.airoadtrip.core.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * User profile model for storing user preferences and settings.
 */
@JsonClass(generateAdapter = true)
data class UserProfile(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String? = null,
    @Json(name = "interests") val interests: Set<UserInterest> = emptySet(),
    @Json(name = "homeLocation") val homeLocation: Location? = null,
    @Json(name = "distanceUnit") val distanceUnit: DistanceUnit = DistanceUnit.MILES,
    @Json(name = "voiceSpeed") val voiceSpeed: Float = 1.0f, // 0.5x to 2.0x
    @Json(name = "notificationsEnabled") val notificationsEnabled: Boolean = true,
    @Json(name = "createdAt") val createdAt: Long = System.currentTimeMillis()
) {
    /**
     * Returns whether the profile is complete (has name and at least one interest).
     */
    fun isComplete(): Boolean = !name.isNullOrBlank() && interests.isNotEmpty()

    /**
     * Returns formatted interests as a comma-separated string.
     */
    fun formattedInterests(): String {
        return interests.joinToString(", ") { it.displayName }
    }
}

/**
 * User interests for personalized narration.
 * Matches the iOS UserInterest enum.
 */
enum class UserInterest(val displayName: String, val description: String) {
    HISTORY("History", "Historical context and significant events"),
    ARCHITECTURE("Architecture", "Building design and architectural styles"),
    NATURE("Nature", "Natural features and wildlife"),
    FOOD("Food & Dining", "Local cuisine and dining experiences"),
    ART_CULTURE("Art & Culture", "Art galleries, museums, and cultural sites"),
    SCIENCE_TECH("Science & Technology", "Scientific discoveries and technological innovation"),
    LOCAL_STORIES("Local Stories", "Local legends, folklore, and community stories"),
    PHOTOGRAPHY("Photography", "Scenic views and photo opportunities");

    companion object {
        fun fromString(value: String): UserInterest? {
            return values().find {
                it.name.equals(value, ignoreCase = true) ||
                it.displayName.equals(value, ignoreCase = true)
            }
        }

        fun all(): List<UserInterest> = values().toList()
    }
}

/**
 * Distance unit preference.
 */
enum class DistanceUnit(val displayName: String) {
    MILES("Miles"),
    KILOMETERS("Kilometers");

    fun convert(miles: Double): Double {
        return when (this) {
            MILES -> miles
            KILOMETERS -> miles * 1.60934
        }
    }

    fun symbol(): String {
        return when (this) {
            MILES -> "mi"
            KILOMETERS -> "km"
        }
    }
}
