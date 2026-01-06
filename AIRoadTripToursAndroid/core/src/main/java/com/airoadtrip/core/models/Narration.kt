package com.airoadtrip.core.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Narration model for tour audio content.
 */
@JsonClass(generateAdapter = true)
data class Narration(
    @Json(name = "id") val id: String,
    @Json(name = "poiId") val poiId: String,
    @Json(name = "text") val text: String,
    @Json(name = "type") val type: NarrationType,
    @Json(name = "duration") val duration: Int, // seconds
    @Json(name = "createdAt") val createdAt: Long = System.currentTimeMillis(),
    @Json(name = "sources") val sources: List<String> = emptyList() // Attribution
) {
    /**
     * Returns formatted duration string.
     */
    fun formattedDuration(): String {
        val minutes = duration / 60
        val seconds = duration % 60
        return when {
            minutes > 0 -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }

    /**
     * Returns estimated word count (rough estimate).
     */
    fun wordCount(): Int = text.split("\\s+".toRegex()).size

    /**
     * Returns whether this narration has source attribution.
     */
    fun hasAttribution(): Boolean = sources.isNotEmpty()
}

/**
 * Narration types based on proximity phases.
 */
enum class NarrationType(val displayName: String, val targetDuration: Int) {
    INTRODUCTION("Introduction", 60), // 1 minute - tour overview
    TEASER("Approaching", 30), // 30 seconds - brief teaser
    DETAILED("Detailed", 90), // 90 seconds - comprehensive info
    ARRIVAL("Arrival", 15), // 15 seconds - arrival prompt
    GUIDED("Guided Tour", 180); // 3 minutes - deep dive

    companion object {
        fun fromString(value: String): NarrationType {
            return values().find {
                it.name.equals(value, ignoreCase = true) ||
                it.displayName.equals(value, ignoreCase = true)
            } ?: TEASER
        }
    }
}

/**
 * Proximity event for triggering narration.
 */
sealed class ProximityPhase {
    data class Introduction(val tour: Tour) : ProximityPhase()
    data class Approaching(val poi: POI, val etaMinutes: Int) : ProximityPhase()
    data class Detailed(val poi: POI, val etaMinutes: Int) : ProximityPhase()
    data class Arrival(val poi: POI) : ProximityPhase()
    data class Passed(val poi: POI) : ProximityPhase()
}
