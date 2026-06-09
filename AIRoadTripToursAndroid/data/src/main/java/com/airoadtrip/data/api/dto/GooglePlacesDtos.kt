package com.airoadtrip.data.api.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Google Places nearby search response DTO.
 */
@JsonClass(generateAdapter = true)
data class GooglePlacesSearchResponse(
    @Json(name = "results") val results: List<GooglePlace>? = null,
    @Json(name = "status") val status: String,
    @Json(name = "error_message") val errorMessage: String? = null
)

/**
 * Google Place details response DTO.
 */
@JsonClass(generateAdapter = true)
data class GooglePlaceDetailsResponse(
    @Json(name = "result") val result: GooglePlace? = null,
    @Json(name = "status") val status: String,
    @Json(name = "error_message") val errorMessage: String? = null
)

/**
 * Google Place DTO.
 */
@JsonClass(generateAdapter = true)
data class GooglePlace(
    @Json(name = "place_id") val placeId: String,
    @Json(name = "name") val name: String,
    @Json(name = "formatted_address") val formattedAddress: String? = null,
    @Json(name = "geometry") val geometry: GoogleGeometry? = null,
    @Json(name = "types") val types: List<String>? = null,
    @Json(name = "rating") val rating: Double? = null,
    @Json(name = "user_ratings_total") val userRatingsTotal: Int? = null,
    @Json(name = "price_level") val priceLevel: Int? = null,
    @Json(name = "photos") val photos: List<GooglePhoto>? = null,
    @Json(name = "reviews") val reviews: List<GoogleReview>? = null,
    @Json(name = "opening_hours") val openingHours: GoogleOpeningHours? = null
)

/**
 * Google Place geometry DTO.
 */
@JsonClass(generateAdapter = true)
data class GoogleGeometry(
    @Json(name = "location") val location: GoogleLocation
)

/**
 * Google location DTO.
 */
@JsonClass(generateAdapter = true)
data class GoogleLocation(
    @Json(name = "lat") val lat: Double,
    @Json(name = "lng") val lng: Double
)

/**
 * Google photo DTO.
 */
@JsonClass(generateAdapter = true)
data class GooglePhoto(
    @Json(name = "photo_reference") val photoReference: String,
    @Json(name = "height") val height: Int,
    @Json(name = "width") val width: Int,
    @Json(name = "html_attributions") val htmlAttributions: List<String>? = null
) {
    /**
     * Constructs photo URL using the photo reference.
     * Note: Requires API key at runtime.
     */
    fun getPhotoUrl(apiKey: String, maxWidth: Int = 400): String {
        return "https://maps.googleapis.com/maps/api/place/photo?maxwidth=$maxWidth&photo_reference=$photoReference&key=$apiKey"
    }
}

/**
 * Google review DTO.
 */
@JsonClass(generateAdapter = true)
data class GoogleReview(
    @Json(name = "author_name") val authorName: String,
    @Json(name = "rating") val rating: Int,
    @Json(name = "text") val text: String,
    @Json(name = "time") val time: Long
)

/**
 * Google opening hours DTO.
 */
@JsonClass(generateAdapter = true)
data class GoogleOpeningHours(
    @Json(name = "open_now") val openNow: Boolean? = null,
    @Json(name = "weekday_text") val weekdayText: List<String>? = null
)
