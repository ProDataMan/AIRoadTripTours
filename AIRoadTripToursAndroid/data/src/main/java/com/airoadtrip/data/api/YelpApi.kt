package com.airoadtrip.data.api

import com.airoadtrip.data.api.dto.YelpBusinessSearchResponse
import com.airoadtrip.data.api.dto.YelpBusinessDetailsResponse
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Yelp Fusion API service interface.
 * Documentation: https://docs.developer.yelp.com/reference/v3_business_search
 */
interface YelpApi {

    /**
     * Search for businesses by location and category.
     *
     * @param latitude Latitude of the location
     * @param longitude Longitude of the location
     * @param categories Comma-separated category filters (e.g., "restaurants,cafes")
     * @param radius Search radius in meters (max 40000)
     * @param limit Number of results to return (max 50)
     * @param authorization Bearer token for authentication
     */
    @GET("v3/businesses/search")
    suspend fun searchBusinesses(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("categories") categories: String? = null,
        @Query("radius") radius: Int = 8000, // ~5 miles
        @Query("limit") limit: Int = 20,
        @Header("Authorization") authorization: String
    ): YelpBusinessSearchResponse

    /**
     * Get detailed information about a specific business.
     *
     * @param id Yelp business ID
     * @param authorization Bearer token for authentication
     */
    @GET("v3/businesses/{id}")
    suspend fun getBusinessDetails(
        @Path("id") id: String,
        @Header("Authorization") authorization: String
    ): YelpBusinessDetailsResponse
}
