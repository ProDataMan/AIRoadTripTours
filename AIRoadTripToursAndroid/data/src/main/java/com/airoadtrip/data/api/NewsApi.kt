package com.airoadtrip.data.api

import com.airoadtrip.data.api.dto.NewsApiResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * NewsAPI service interface.
 * Documentation: https://newsapi.org/docs
 */
interface NewsApi {

    /**
     * Search for news articles by keywords and location.
     *
     * @param query Search query (e.g., location name)
     * @param apiKey API key
     * @param language Language code (e.g., "en")
     * @param sortBy Sort order (relevancy, popularity, publishedAt)
     * @param pageSize Number of results to return (max 100)
     */
    @GET("v2/everything")
    suspend fun searchArticles(
        @Query("q") query: String,
        @Query("apiKey") apiKey: String,
        @Query("language") language: String = "en",
        @Query("sortBy") sortBy: String = "relevancy",
        @Query("pageSize") pageSize: Int = 5
    ): NewsApiResponse
}
