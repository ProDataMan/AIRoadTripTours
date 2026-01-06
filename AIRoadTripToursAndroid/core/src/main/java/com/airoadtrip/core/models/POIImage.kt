package com.airoadtrip.core.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * POI image model representing an image from various sources.
 * Matches the iOS POIImage model for cross-platform compatibility.
 */
@JsonClass(generateAdapter = true)
data class POIImage(
    @Json(name = "url") val url: String,
    @Json(name = "thumbnailUrl") val thumbnailURL: String? = null,
    @Json(name = "width") val width: Int? = null,
    @Json(name = "height") val height: Int? = null,
    @Json(name = "attribution") val attribution: String? = null,
    @Json(name = "source") val source: ImageSource = ImageSource.UNKNOWN,
    @Json(name = "caption") val caption: String? = null
) {
    /**
     * Returns the best URL to use (thumbnail if available, otherwise full).
     */
    fun bestUrl(): String = thumbnailURL ?: url

    /**
     * Returns whether this image has been cached locally.
     */
    fun isCached(): Boolean = source == ImageSource.DISK_CACHE

    /**
     * Returns a display-friendly attribution string.
     */
    fun formattedAttribution(): String {
        return when {
            attribution != null -> "Photo: $attribution"
            source != ImageSource.UNKNOWN -> "Photo from ${source.displayName}"
            else -> "Unknown source"
        }
    }
}

/**
 * Image source types.
 */
enum class ImageSource(val displayName: String) {
    WIKIPEDIA("Wikipedia"),
    YELP("Yelp"),
    GOOGLE_PLACES("Google Places"),
    OPENWEATHERMAP("OpenWeatherMap"),
    DISK_CACHE("Cache"),
    UNKNOWN("Unknown");

    companion object {
        fun fromString(value: String): ImageSource {
            return values().find {
                it.name.equals(value, ignoreCase = true) ||
                it.displayName.equals(value, ignoreCase = true)
            } ?: UNKNOWN
        }
    }
}
