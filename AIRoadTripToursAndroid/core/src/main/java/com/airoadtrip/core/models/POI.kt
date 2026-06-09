package com.airoadtrip.core.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Point of Interest model representing a location on a tour.
 * Matches the iOS POI model for cross-platform compatibility.
 */
@JsonClass(generateAdapter = true)
data class POI(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "category") val category: POICategory,
    @Json(name = "location") val location: Location,
    @Json(name = "description") val description: String? = null,
    @Json(name = "tags") val tags: List<String> = emptyList(),
    @Json(name = "distance") val distance: Double? = null, // miles from user
    @Json(name = "rating") val rating: POIRating? = null,
    @Json(name = "enrichmentData") val enrichmentData: Map<String, Any>? = null,
    @Json(name = "images") val images: List<String> = emptyList(),
    @Json(name = "fullDescription") val fullDescription: String? = null,
    @Json(name = "wikipediaUrl") val wikipediaUrl: String? = null,

    // Places API cost tracking (in USD)
    @Json(name = "placesApiCost") val placesApiCost: PlacesAPICost = PlacesAPICost()
) {
    /**
     * Returns a display-friendly distance string.
     */
    fun formattedDistance(): String {
        return distance?.let { "%.1f miles".format(it) } ?: "Unknown distance"
    }

    /**
     * Returns the primary image URL if available.
     */
    fun imageUrl(): String? {
        return enrichmentData?.get("imageUrl") as? String
    }
}

/**
 * User rating and review information matching iOS POIRating.
 */
@JsonClass(generateAdapter = true)
data class POIRating(
    @Json(name = "averageRating") val averageRating: Double, // 0.0 to 5.0
    @Json(name = "totalRatings") val totalRatings: Int,
    @Json(name = "priceLevel") val priceLevel: Int? = null // 1-4, where 1 is least expensive
)

/**
 * Geographic location coordinates.
 */
@JsonClass(generateAdapter = true)
data class Location(
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double
) {
    /**
     * Calculates distance to another location in miles.
     */
    fun distanceTo(other: Location): Double {
        val earthRadiusMiles = 3959.0
        val dLat = Math.toRadians(other.latitude - latitude)
        val dLon = Math.toRadians(other.longitude - longitude)

        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(latitude)) *
                Math.cos(Math.toRadians(other.latitude)) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2)

        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return earthRadiusMiles * c
    }
}

/**
 * POI category types matching iOS implementation.
 */
enum class POICategory(val displayName: String, val icon: String) {
    RESTAURANT("Restaurant", "restaurant"),
    CAFE("Cafe", "local_cafe"),
    ATTRACTION("Attraction", "attractions"),
    LANDMARK("Landmark", "place"),
    MUSEUM("Museum", "museum"),
    ART_GALLERY("Art Gallery", "palette"),
    PARK("Park", "park"),
    HISTORIC("Historic Site", "account_balance"),
    WATERFALL("Waterfall", "water"),
    BEACH("Beach", "beach_access"),
    LAKE("Lake", "water"),
    HIKING("Hiking", "hiking"),
    VIEWPOINT("Scenic Viewpoint", "landscape"),
    HOTEL("Hotel", "hotel"),
    LAUNDROMAT("Laundromat", "local_laundry_service"),
    EV_CHARGER("EV Charger", "ev_station"),
    SHOPPING("Shopping", "shopping_bag"),
    ENTERTAINMENT("Entertainment", "theaters"),
    ZOO("Zoo", "pets"),
    AQUARIUM("Aquarium", "water_drop"),
    THEME_PARK("Theme Park", "celebration"),
    GOVERNMENT("Government", "account_balance");

    companion object {
        fun fromString(value: String): POICategory {
            return values().find {
                it.name.equals(value, ignoreCase = true) ||
                it.displayName.equals(value, ignoreCase = true)
            } ?: ATTRACTION
        }
    }
}

/**
 * Tracks Google Places API costs for a POI.
 * All costs in USD.
 */
@JsonClass(generateAdapter = true)
data class PlacesAPICost(
    @Json(name = "searchCost") val searchCost: Double = 0.0, // Cost to find this POI
    @Json(name = "detailsCost") val detailsCost: Double = 0.0, // Cost for place details
    @Json(name = "photosCost") val photosCost: Double = 0.0, // Cost for photos
    @Json(name = "geocodingCost") val geocodingCost: Double = 0.0, // Cost for geocoding
    @Json(name = "lastUpdated") val lastUpdated: Long = System.currentTimeMillis()
) {
    /**
     * Total Places API cost for this POI.
     */
    val totalCost: Double
        get() = searchCost + detailsCost + photosCost + geocodingCost

    /**
     * Records a search cost.
     */
    fun withSearchCost(): PlacesAPICost {
        return copy(
            searchCost = APIServicePricing.GoogleMaps.PLACE_SEARCH_PER_REQUEST,
            lastUpdated = System.currentTimeMillis()
        )
    }

    /**
     * Records place details costs (basic + contact + atmosphere).
     */
    fun withDetailsCost(includeContact: Boolean = true, includeAtmosphere: Boolean = true): PlacesAPICost {
        var cost = APIServicePricing.GoogleMaps.PLACE_DETAILS_BASIC_PER_REQUEST
        if (includeContact) cost += APIServicePricing.GoogleMaps.PLACE_DETAILS_CONTACT_PER_REQUEST
        if (includeAtmosphere) cost += APIServicePricing.GoogleMaps.PLACE_DETAILS_ATMOSPHERE_PER_REQUEST

        return copy(
            detailsCost = cost,
            lastUpdated = System.currentTimeMillis()
        )
    }

    /**
     * Records photo fetch costs.
     */
    fun withPhotosCost(photoCount: Int): PlacesAPICost {
        return copy(
            photosCost = APIServicePricing.GoogleMaps.PLACE_PHOTO_PER_REQUEST * photoCount,
            lastUpdated = System.currentTimeMillis()
        )
    }

    /**
     * Records geocoding cost.
     */
    fun withGeocodingCost(): PlacesAPICost {
        return copy(
            geocodingCost = APIServicePricing.GoogleMaps.GEOCODING_PER_REQUEST,
            lastUpdated = System.currentTimeMillis()
        )
    }
}
