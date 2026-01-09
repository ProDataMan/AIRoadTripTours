package com.airoadtrip.data.api.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * NewsAPI response DTO.
 */
@JsonClass(generateAdapter = true)
data class NewsApiResponse(
    @Json(name = "status") val status: String,
    @Json(name = "totalResults") val totalResults: Int,
    @Json(name = "articles") val articles: List<NewsArticle>? = null
)

/**
 * NewsAPI article DTO.
 */
@JsonClass(generateAdapter = true)
data class NewsArticle(
    @Json(name = "source") val source: NewsSource? = null,
    @Json(name = "author") val author: String? = null,
    @Json(name = "title") val title: String,
    @Json(name = "description") val description: String? = null,
    @Json(name = "url") val url: String,
    @Json(name = "urlToImage") val urlToImage: String? = null,
    @Json(name = "publishedAt") val publishedAt: String,
    @Json(name = "content") val content: String? = null
)

/**
 * NewsAPI source DTO.
 */
@JsonClass(generateAdapter = true)
data class NewsSource(
    @Json(name = "id") val id: String? = null,
    @Json(name = "name") val name: String
)
