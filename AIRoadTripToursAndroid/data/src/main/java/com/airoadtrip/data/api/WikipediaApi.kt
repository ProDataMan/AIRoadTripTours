package com.airoadtrip.data.api

import com.airoadtrip.data.api.dto.WikipediaSearchResponse
import com.airoadtrip.data.api.dto.WikipediaPageResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Wikipedia API service interface.
 * Documentation: https://www.mediawiki.org/wiki/API:Main_page
 */
interface WikipediaApi {

    /**
     * Search for Wikipedia articles by geographic coordinates.
     *
     * @param latitude Latitude coordinate
     * @param longitude Longitude coordinate
     * @param radius Search radius in meters (max 10000)
     * @param limit Number of results to return (max 500)
     */
    @GET("w/api.php")
    suspend fun searchNearby(
        @Query("action") action: String = "query",
        @Query("format") format: String = "json",
        @Query("list") list: String = "geosearch",
        @Query("gscoord") coordinates: String, // "latitude|longitude"
        @Query("gsradius") radius: Int = 5000,
        @Query("gslimit") limit: Int = 10
    ): WikipediaSearchResponse

    /**
     * Get page details including extract and images.
     *
     * @param pageIds Pipe-separated page IDs
     */
    @GET("w/api.php")
    suspend fun getPages(
        @Query("action") action: String = "query",
        @Query("format") format: String = "json",
        @Query("prop") properties: String = "extracts|pageimages|coordinates",
        @Query("exintro") exintro: Boolean = true,
        @Query("explaintext") explaintext: Boolean = true,
        @Query("piprop") piprop: String = "thumbnail|original",
        @Query("pithumbsize") pithumbsize: Int = 500,
        @Query("pageids") pageIds: String
    ): WikipediaPageResponse
}
