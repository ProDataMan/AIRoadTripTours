package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.POI
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.repository.AIService
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject

/**
 * Use case for enriching POI descriptions using AI when descriptions are missing or inadequate.
 *
 * Generates high-quality, contextual descriptions for POIs that:
 * - Have no description
 * - Have only address as description
 * - Have very short descriptions (less than 20 characters)
 */
class EnrichPOIDescriptionUseCase @Inject constructor(
    private val aiService: AIService
) {
    /**
     * Enriches POI with AI-generated description if needed.
     *
     * @param poi POI to enrich
     * @return Updated POI with description, or original if enrichment not needed or failed
     */
    suspend operator fun invoke(poi: POI): POI {
        // Check if POI needs description enrichment
        if (!needsEnrichment(poi)) {
            return poi
        }

        // Generate description using AI service
        val descriptionResult = aiService.generatePOIDescription(poi)

        return descriptionResult.fold(
            onSuccess = { description ->
                android.util.Log.d(TAG, "✅ Generated description for ${poi.name}: ${description.take(50)}...")

                // Update POI with generated description
                // Store in fullDescription to preserve original description if it exists
                val currentDesc = poi.description
                poi.copy(
                    fullDescription = description,
                    description = if (currentDesc.isNullOrBlank() || (!currentDesc.isNullOrBlank() && isAddressOnly(currentDesc))) {
                        description
                    } else {
                        currentDesc
                    }
                )
            },
            onFailure = { error ->
                android.util.Log.w(TAG, "⚠️ Failed to generate description for ${poi.name}: ${error.message}")
                poi // Return original POI if AI generation fails
            }
        )
    }

    /**
     * Determines if a POI needs description enrichment.
     */
    private fun needsEnrichment(poi: POI): Boolean {
        // Already has a good fullDescription
        val fullDesc = poi.fullDescription
        if (!fullDesc.isNullOrBlank() && fullDesc.length >= 50) {
            return false
        }

        // No description at all
        val desc = poi.description
        if (desc.isNullOrBlank()) {
            return true
        }

        // Very short description (likely not useful)
        if (desc.length < 20) {
            return true
        }

        // Description is just an address (common for Google Places)
        if (isAddressOnly(desc)) {
            return true
        }

        return false
    }

    /**
     * Checks if description appears to be just an address.
     */
    private fun isAddressOnly(description: String): Boolean {
        val addressIndicators = listOf(
            "street", "avenue", "road", "blvd", "boulevard", "drive", "lane",
            "st ", " st,", "ave ", " ave,", "rd ", " rd,",
            ", ", " #", "suite", "unit"
        )

        val lowerDescription = description.lowercase()

        // If description contains multiple address indicators and is short, it's likely just an address
        val indicatorCount = addressIndicators.count { lowerDescription.contains(it) }

        return indicatorCount >= 2 && description.length < 100
    }

    /**
     * Enriches multiple POIs in parallel.
     */
    suspend fun enrichMultiple(pois: List<POI>): List<POI> {
        return coroutineScope {
            pois.map { poi ->
                async {
                    invoke(poi)
                }
            }.map { it.await() }
        }
    }

    companion object {
        private const val TAG = "EnrichPOIDescription"
    }
}
