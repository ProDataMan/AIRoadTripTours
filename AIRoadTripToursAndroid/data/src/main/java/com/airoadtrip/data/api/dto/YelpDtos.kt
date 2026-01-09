package com.airoadtrip.data.api.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Yelp business search response DTO.
 */
@JsonClass(generateAdapter = true)
data class YelpBusinessSearchResponse(
    @Json(name = "businesses") val businesses: List<YelpBusiness>,
    @Json(name = "total") val total: Int,
    @Json(name = "region") val region: YelpRegion? = null
)

/**
 * Yelp business details response DTO.
 */
@JsonClass(generateAdapter = true)
data class YelpBusinessDetailsResponse(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "image_url") val imageUrl: String? = null,
    @Json(name = "url") val url: String? = null,
    @Json(name = "phone") val phone: String? = null,
    @Json(name = "rating") val rating: Double? = null,
    @Json(name = "review_count") val reviewCount: Int? = null,
    @Json(name = "categories") val categories: List<YelpCategory>? = null,
    @Json(name = "location") val location: YelpLocation? = null,
    @Json(name = "coordinates") val coordinates: YelpCoordinates? = null,
    @Json(name = "photos") val photos: List<String>? = null,
    @Json(name = "hours") val hours: List<YelpHours>? = null,
    @Json(name = "price") val price: String? = null
)

/**
 * Yelp business DTO.
 */
@JsonClass(generateAdapter = true)
data class YelpBusiness(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "image_url") val imageUrl: String? = null,
    @Json(name = "url") val url: String? = null,
    @Json(name = "rating") val rating: Double? = null,
    @Json(name = "review_count") val reviewCount: Int? = null,
    @Json(name = "categories") val categories: List<YelpCategory>? = null,
    @Json(name = "location") val location: YelpLocation? = null,
    @Json(name = "coordinates") val coordinates: YelpCoordinates? = null,
    @Json(name = "distance") val distance: Double? = null, // meters
    @Json(name = "price") val price: String? = null
)

/**
 * Yelp category DTO.
 */
@JsonClass(generateAdapter = true)
data class YelpCategory(
    @Json(name = "alias") val alias: String,
    @Json(name = "title") val title: String
)

/**
 * Yelp location DTO.
 */
@JsonClass(generateAdapter = true)
data class YelpLocation(
    @Json(name = "address1") val address1: String? = null,
    @Json(name = "address2") val address2: String? = null,
    @Json(name = "address3") val address3: String? = null,
    @Json(name = "city") val city: String? = null,
    @Json(name = "state") val state: String? = null,
    @Json(name = "zip_code") val zipCode: String? = null,
    @Json(name = "country") val country: String? = null,
    @Json(name = "display_address") val displayAddress: List<String>? = null
) {
    fun formattedAddress(): String {
        return displayAddress?.joinToString(", ") ?: ""
    }
}

/**
 * Yelp coordinates DTO.
 */
@JsonClass(generateAdapter = true)
data class YelpCoordinates(
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double
)

/**
 * Yelp region DTO.
 */
@JsonClass(generateAdapter = true)
data class YelpRegion(
    @Json(name = "center") val center: YelpCoordinates
)

/**
 * Yelp business hours DTO.
 */
@JsonClass(generateAdapter = true)
data class YelpHours(
    @Json(name = "is_open_now") val isOpenNow: Boolean? = null,
    @Json(name = "hours_type") val hoursType: String? = null,
    @Json(name = "open") val open: List<YelpOpenHours>? = null
)

/**
 * Yelp open hours DTO.
 */
@JsonClass(generateAdapter = true)
data class YelpOpenHours(
    @Json(name = "day") val day: Int, // 0 = Monday, 6 = Sunday
    @Json(name = "start") val start: String, // 24-hour format (e.g., "0800")
    @Json(name = "end") val end: String, // 24-hour format (e.g., "2300")
    @Json(name = "is_overnight") val isOvernight: Boolean? = null
)
