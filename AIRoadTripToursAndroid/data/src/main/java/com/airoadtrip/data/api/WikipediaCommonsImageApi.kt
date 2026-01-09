package com.airoadtrip.data.api

import com.airoadtrip.data.api.dto.WikipediaImagesResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Wikipedia Commons image API for fetching multiple images from articles.
 * Documentation: https://www.mediawiki.org/wiki/API:Images
 */
interface WikipediaCommonsImageApi {

    /**
     * Search for Wikipedia article by title.
     */
    @GET("w/api.php")
    suspend fun searchByTitle(
        @Query("action") action: String = "query",
        @Query("format") format: String = "json",
        @Query("list") list: String = "search",
        @Query("srsearch") searchQuery: String,
        @Query("srlimit") limit: Int = 1
    ): com.airoadtrip.data.api.dto.WikipediaTitleSearchResponse

    /**
     * Get images from a Wikipedia article.
     */
    @GET("w/api.php")
    suspend fun getArticleImages(
        @Query("action") action: String = "query",
        @Query("format") format: String = "json",
        @Query("titles") titles: String,
        @Query("prop") prop: String = "images",
        @Query("imlimit") limit: Int = 5
    ): WikipediaImagesResponse

    /**
     * Get image URL from image title.
     */
    @GET("w/api.php")
    suspend fun getImageInfo(
        @Query("action") action: String = "query",
        @Query("format") format: String = "json",
        @Query("titles") titles: String,
        @Query("prop") prop: String = "imageinfo",
        @Query("iiprop") iiprop: String = "url",
        @Query("iiurlwidth") iiurlwidth: Int = 800
    ): com.airoadtrip.data.api.dto.WikipediaImageInfoResponse
}
