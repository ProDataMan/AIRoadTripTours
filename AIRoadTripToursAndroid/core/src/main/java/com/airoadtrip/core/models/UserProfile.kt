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
    @Json(name = "preferredCategories") val preferredCategories: Set<POICategory> = emptySet(),
    @Json(name = "homeLocation") val homeLocation: Location? = null,
    @Json(name = "distanceUnit") val distanceUnit: DistanceUnit = DistanceUnit.MILES,
    @Json(name = "voiceSpeed") val voiceSpeed: Float = 1.0f, // 0.5x to 2.0x
    @Json(name = "notificationsEnabled") val notificationsEnabled: Boolean = true,
    @Json(name = "createdAt") val createdAt: Long = System.currentTimeMillis(),
    @Json(name = "tokenBalance") val tokenBalance: Int = 100,
    @Json(name = "totalTokensEarned") val totalTokensEarned: Int = 100,
    @Json(name = "totalTokensSpent") val totalTokensSpent: Int = 0,
    @Json(name = "isAdmin") val isAdmin: Boolean = false // Admin access flag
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

    /**
     * Returns preferred POI categories for filtering.
     * Uses explicitly selected categories if available, otherwise derives from interests.
     */
    fun getPreferredPOICategories(): Set<POICategory> {
        return if (preferredCategories.isNotEmpty()) {
            preferredCategories
        } else {
            interests.flatMap { it.toPOICategories() }.toSet()
        }
    }

    /**
     * Awards tokens to the user for completing a reward action.
     */
    fun awardTokens(amount: Int, reason: String): UserProfile {
        return copy(
            tokenBalance = tokenBalance + amount,
            totalTokensEarned = totalTokensEarned + amount
        )
    }

    /**
     * Spends tokens from the user's balance.
     * @throws TokenError.InsufficientBalance if balance is insufficient
     */
    fun spendTokens(amount: Int): UserProfile {
        require(tokenBalance >= amount) {
            "Insufficient token balance. Required: $amount, Available: $tokenBalance"
        }
        return copy(
            tokenBalance = tokenBalance - amount,
            totalTokensSpent = totalTokensSpent + amount
        )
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

    /**
     * Maps this interest to relevant POI categories.
     */
    fun toPOICategories(): List<POICategory> {
        return when (this) {
            HISTORY -> listOf(POICategory.HISTORIC, POICategory.MUSEUM, POICategory.LANDMARK)
            ARCHITECTURE -> listOf(POICategory.HISTORIC, POICategory.MUSEUM, POICategory.LANDMARK)
            NATURE -> listOf(POICategory.PARK, POICategory.BEACH, POICategory.LAKE, POICategory.WATERFALL, POICategory.HIKING, POICategory.VIEWPOINT)
            FOOD -> listOf(POICategory.RESTAURANT, POICategory.CAFE)
            ART_CULTURE -> listOf(POICategory.MUSEUM, POICategory.ART_GALLERY, POICategory.ENTERTAINMENT, POICategory.LANDMARK)
            SCIENCE_TECH -> listOf(POICategory.MUSEUM, POICategory.AQUARIUM, POICategory.ZOO)
            LOCAL_STORIES -> listOf(POICategory.LANDMARK, POICategory.HISTORIC, POICategory.MUSEUM)
            PHOTOGRAPHY -> listOf(POICategory.VIEWPOINT, POICategory.BEACH, POICategory.PARK, POICategory.LAKE, POICategory.WATERFALL, POICategory.LANDMARK)
        }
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
