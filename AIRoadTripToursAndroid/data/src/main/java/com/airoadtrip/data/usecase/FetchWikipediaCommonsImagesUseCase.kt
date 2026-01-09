package com.airoadtrip.data.usecase

import com.airoadtrip.core.models.POI
import com.airoadtrip.data.api.WikipediaCommonsImageApi
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Use case for fetching free images from Wikipedia Commons.
 * Prioritizes free sources over paid APIs.
 */
@Singleton
class FetchWikipediaCommonsImagesUseCase @Inject constructor(
    private val wikipediaCommonsApi: WikipediaCommonsImageApi
) {
    /**
     * Fetches images from Wikipedia Commons for a POI.
     *
     * @param poi The POI to fetch images for
     * @param limit Maximum number of images to return (default: 5)
     * @return List of image URLs from Wikipedia Commons
     */
    suspend operator fun invoke(poi: POI, limit: Int = 5): List<String> {
        return try {
            // Search for Wikipedia article by POI name
            val searchResponse = wikipediaCommonsApi.searchByTitle(
                searchQuery = poi.name
            )

            val pageTitle = searchResponse.query?.search?.firstOrNull()?.title
            if (pageTitle == null) {
                android.util.Log.d(TAG, "No Wikipedia article found for ${poi.name}")
                return emptyList()
            }

            // Fetch images from the article
            val imagesResponse = wikipediaCommonsApi.getArticleImages(
                titles = pageTitle,
                limit = limit
            )

            val images = imagesResponse.query?.pages?.values?.firstOrNull()?.images
            if (images.isNullOrEmpty()) {
                android.util.Log.d(TAG, "No images found in Wikipedia article for $pageTitle")
                return emptyList()
            }

            // Fetch actual image URLs
            val imageUrls = mutableListOf<String>()
            for (image in images.take(limit)) {
                val imageTitle = image.title

                // Skip non-photo images (icons, logos, etc.)
                if (shouldSkipImage(imageTitle)) {
                    continue
                }

                // Fetch image URL
                val imageInfoResponse = wikipediaCommonsApi.getImageInfo(
                    titles = imageTitle
                )

                val thumbUrl = imageInfoResponse.query?.pages?.values
                    ?.firstOrNull()?.imageinfo?.firstOrNull()?.thumburl

                if (thumbUrl != null) {
                    imageUrls.add(thumbUrl)
                }
            }

            android.util.Log.d(TAG, "✅ Found ${imageUrls.size} Wikipedia Commons images for ${poi.name}")
            imageUrls

        } catch (e: Exception) {
            android.util.Log.e(TAG, "⚠️ Failed to fetch Wikipedia Commons images for ${poi.name}", e)
            emptyList()
        }
    }

    private fun shouldSkipImage(title: String): Boolean {
        val lowercased = title.lowercase()

        // Skip common non-photo images
        val skipPatterns = listOf(
            "icon",
            "logo",
            "flag",
            "coat_of_arms",
            "symbol",
            "emblem",
            "wikisource",
            "wikiquote",
            "commons-logo",
            "red_pencil",
            "question_book",
            "ambox",
            ".svg",
            ".png" // Often icons/logos
        )

        return skipPatterns.any { lowercased.contains(it) }
    }

    companion object {
        private const val TAG = "WikipediaCommonsImages"
    }
}
