package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.Tour
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.model.TourIntroduction
import com.airoadtrip.domain.model.POIIntroNarration
import com.airoadtrip.domain.repository.AIService
import com.airoadtrip.domain.service.CachedNarrationService
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject

/**
 * Use case for generating tour introduction narration.
 *
 * Cost: one AI call for the welcome (prompt-cached, so replaying a tour is free) plus,
 * per POI, the cached POI narration - the same text used later while driving, so a
 * POI is only ever paid for once across introductions, tours and users.
 */
class GenerateTourIntroductionUseCase @Inject constructor(
    private val aiService: AIService,
    private val narrationService: CachedNarrationService
) {
    suspend operator fun invoke(
        tour: Tour
    ): Result<TourIntroduction> = coroutineScope {
        val interests = tour.userInterests.map { it.name.lowercase() }
        var aiFailureCount = 0

        // Generate welcome narration using AI service
        val welcomeNarration = aiService.generateTourIntroduction(tour.name, tour.pois, interests).fold(
            onSuccess = {
                android.util.Log.d("TourIntro", "✅ AI generated welcome narration")
                it
            },
            onFailure = { error ->
                aiFailureCount++
                android.util.Log.e("TourIntro", "❌ AI failed for welcome narration: ${error.message}")
                generateLocalIntroduction(tour)
            }
        )

        // Use each POI's cached narration summary (generated at most once per POI)
        val poiNarrations = tour.pois.mapIndexed { index, poi ->
            async {
                val cached = (narrationService.getNarration(poi) as? Result.Success)?.data
                val narration = if (cached != null && !narrationService.isLocalFallback(cached)) {
                    cached.summaryText
                } else {
                    aiFailureCount++
                    android.util.Log.e("TourIntro", "❌ AI narration unavailable for ${poi.name}")
                    generateLocalPOISummary(poi)
                }

                // Prepend POI name to narration so it's spoken first
                val fullNarration = "${poi.name}. $narration"

                POIIntroNarration(
                    poi = poi,
                    introText = fullNarration,
                    audioFilePath = null
                )
            }
        }.awaitAll()

        // Add closing narration
        val closingNarration = buildClosingNarration(tour)

        // Log AI service status
        val totalAICalls = tour.pois.size + 1 // POIs + welcome
        if (aiFailureCount > 0) {
            android.util.Log.w("TourIntro", "⚠️ AI SERVICE WARNING: $aiFailureCount of $totalAICalls narrations failed. Using fallback text.")
        } else {
            android.util.Log.i("TourIntro", "✅ AI SERVICE OK: All narrations generated successfully")
        }

        Result.Success(
            TourIntroduction(
                tourName = tour.name,
                introText = welcomeNarration,
                audioFilePath = null,
                welcomeNarration = welcomeNarration,
                poiNarrations = poiNarrations,
                closingNarration = closingNarration,
                aiFailureCount = aiFailureCount
            )
        )
    }

    /**
     * Generates local fallback summary when AI is unavailable.
     * Creates varied, category-specific introductions.
     */
    private fun generateLocalPOISummary(poi: com.airoadtrip.core.models.POI): String {
        // If POI has a description, use it
        poi.description?.takeIf { it.isNotBlank() && it.length > 20 }?.let {
            return buildString {
                append(it)
                poi.distance?.let { distance ->
                    append(" It's approximately %.1f miles away.".format(distance))
                }
            }
        }

        // Category-specific fallback intros
        val categoryIntro = when (poi.category.name.lowercase()) {
            "museum", "art" -> "This cultural landmark showcases fascinating exhibits"
            "park", "nature" -> "This scenic outdoor destination offers natural beauty"
            "restaurant", "food" -> "This popular dining spot serves delicious cuisine"
            "historic_site", "monument" -> "This historic landmark tells stories from the past"
            "shopping" -> "This retail destination features unique shopping"
            "entertainment", "theater" -> "This entertainment venue hosts exciting events"
            "beach" -> "This beautiful waterfront location offers coastal views"
            "sports" -> "This athletic venue hosts thrilling competitions"
            else -> "This notable ${poi.category.displayName.lowercase()} offers unique experiences"
        }

        return buildString {
            append("${poi.name}! ")
            append("$categoryIntro")
            poi.distance?.let { distance ->
                append(", located %.1f miles from your starting point".format(distance))
            }
            append(".")
        }
    }

    /**
     * Generates a local introduction when AI service is unavailable.
     */
    private fun generateLocalIntroduction(tour: Tour): String {
        val poiCount = tour.pois.size
        val categories = tour.pois.map { it.category.displayName }.distinct()

        return buildString {
            append("Welcome to ${tour.name}! ")
            append("This tour features $poiCount amazing stops")
            if (categories.isNotEmpty()) {
                append(" including ${categories.joinToString(", ")}")
            }
            append(". ")
            append("Get ready to explore and learn about each location as we visit them.")
        }
    }

    /**
     * Builds closing narration that explains when the tour will begin.
     */
    private fun buildClosingNarration(tour: Tour): String {
        val firstName = tour.pois.firstOrNull()?.name ?: "the first stop"
        return buildString {
            append("That's a preview of all the amazing places on this tour! ")
            append("Use the Navigate to First Stop button below to get directions to $firstName. ")
            append("Once you arrive and get close to $firstName, the tour will begin automatically. ")
            append("Let's start your adventure!")
        }
    }
}
