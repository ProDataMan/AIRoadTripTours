package com.airoadtrip.data.api.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Wikipedia geosearch response DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaSearchResponse(
    @Json(name = "query") val query: WikipediaQuery? = null
)

/**
 * Wikipedia query container.
 */
@JsonClass(generateAdapter = true)
data class WikipediaQuery(
    @Json(name = "geosearch") val geosearch: List<WikipediaGeoResult>? = null,
    @Json(name = "pages") val pages: Map<String, WikipediaPage>? = null
)

/**
 * Wikipedia geosearch result DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaGeoResult(
    @Json(name = "pageid") val pageId: Long,
    @Json(name = "title") val title: String,
    @Json(name = "lat") val lat: Double,
    @Json(name = "lon") val lon: Double,
    @Json(name = "dist") val distance: Double? = null // meters
)

/**
 * Wikipedia page response DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaPageResponse(
    @Json(name = "query") val query: WikipediaQuery? = null
)

/**
 * Wikipedia page details DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaPage(
    @Json(name = "pageid") val pageId: Long,
    @Json(name = "title") val title: String,
    @Json(name = "extract") val extract: String? = null,
    @Json(name = "thumbnail") val thumbnail: WikipediaThumbnail? = null,
    @Json(name = "original") val original: WikipediaImage? = null,
    @Json(name = "coordinates") val coordinates: List<WikipediaCoordinate>? = null
)

/**
 * Wikipedia thumbnail image DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaThumbnail(
    @Json(name = "source") val source: String,
    @Json(name = "width") val width: Int,
    @Json(name = "height") val height: Int
)

/**
 * Wikipedia original image DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaImage(
    @Json(name = "source") val source: String,
    @Json(name = "width") val width: Int,
    @Json(name = "height") val height: Int
)

/**
 * Wikipedia coordinate DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaCoordinate(
    @Json(name = "lat") val lat: Double,
    @Json(name = "lon") val lon: Double,
    @Json(name = "primary") val primary: String? = null
)

/**
 * Wikipedia title search response DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaTitleSearchResponse(
    @Json(name = "query") val query: WikipediaTitleSearchQuery? = null
)

/**
 * Wikipedia title search query DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaTitleSearchQuery(
    @Json(name = "search") val search: List<WikipediaTitleSearchResult>? = null
)

/**
 * Wikipedia title search result DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaTitleSearchResult(
    @Json(name = "title") val title: String
)

/**
 * Wikipedia images response DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaImagesResponse(
    @Json(name = "query") val query: WikipediaImagesQuery? = null
)

/**
 * Wikipedia images query DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaImagesQuery(
    @Json(name = "pages") val pages: Map<String, WikipediaImagesPage>? = null
)

/**
 * Wikipedia images page DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaImagesPage(
    @Json(name = "title") val title: String,
    @Json(name = "images") val images: List<WikipediaImageTitle>? = null
)

/**
 * Wikipedia image title DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaImageTitle(
    @Json(name = "title") val title: String
)

/**
 * Wikipedia image info response DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaImageInfoResponse(
    @Json(name = "query") val query: WikipediaImageInfoQuery? = null
)

/**
 * Wikipedia image info query DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaImageInfoQuery(
    @Json(name = "pages") val pages: Map<String, WikipediaImageInfoPage>? = null
)

/**
 * Wikipedia image info page DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaImageInfoPage(
    @Json(name = "imageinfo") val imageinfo: List<WikipediaImageInfo>? = null
)

/**
 * Wikipedia image info DTO.
 */
@JsonClass(generateAdapter = true)
data class WikipediaImageInfo(
    @Json(name = "thumburl") val thumburl: String? = null,
    @Json(name = "url") val url: String? = null,
    @Json(name = "descriptionurl") val descriptionurl: String? = null
)
