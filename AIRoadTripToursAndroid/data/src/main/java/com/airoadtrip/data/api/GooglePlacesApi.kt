package com.airoadtrip.data.api

import com.airoadtrip.data.api.dto.GooglePlacesSearchResponse
import com.airoadtrip.data.api.dto.GooglePlaceDetailsResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Google Places API service interface.
 * Documentation: https://developers.google.com/maps/documentation/places/web-service
 */
interface GooglePlacesApi {

    /**
     * Search for places nearby using location coordinates.
     *
     * @param location Latitude,longitude coordinates (e.g., "37.7749,-122.4194")
     * @param radius Search radius in meters (max 50000)
     * @param type Place type filter
     * @param key API key
     */
    @GET("maps/api/place/nearbysearch/json")
    suspend fun searchNearby(
        @Query("location") location: String,
        @Query("radius") radius: Int = 5000,
        @Query("type") type: String? = null,
        @Query("key") key: String
    ): GooglePlacesSearchResponse

    /**
     * Get detailed information about a specific place.
     *
     * @param placeId Google Place ID
     * @param fields Comma-separated list of fields to return
     * @param key API key
     */
    @GET("maps/api/place/details/json")
    suspend fun getPlaceDetails(
        @Query("place_id") placeId: String,
        @Query("fields") fields: String = "name,formatted_address,geometry,photos,rating,reviews,types",
        @Query("key") key: String
    ): GooglePlaceDetailsResponse
}
