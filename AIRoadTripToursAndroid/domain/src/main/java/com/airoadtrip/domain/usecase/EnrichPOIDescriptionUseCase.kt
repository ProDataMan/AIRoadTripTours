package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.POI
import com.airoadtrip.core.utils.Result
import com.airoadtrip.core.models.APIService
import com.airoadtrip.domain.service.CachedNarrationService
import com.airoadtrip.domain.service.CostLimits
import com.airoadtrip.domain.service.UsageTracker
import javax.inject.Inject

/**
 * Fills in missing or address-only POI descriptions.
 *
 * Uses the POI's cached tour narration as the description source, so viewing a POI
 * and later touring it share one AI call. Runs only when a POI's detail is viewed,
 * never for every search result, and is skipped once the day's optional AI budget
 * ([CostLimits.DAILY_OPTIONAL_AI_BUDGET_USD]) is spent.
 */
class EnrichPOIDescriptionUseCase @Inject constructor(
    private val narrationService: CachedNarrationService,
    private val usageTracker: UsageTracker
) {
    /**
     * Enriches POI with a narration-based description if needed.
     *
     * @param poi POI to enrich
     * @return Updated POI with description, or original if enrichment not needed or failed
     */
    suspend operator fun invoke(poi: POI): POI {
        if (!needsEnrichment(poi)) {
            return poi
        }

        // Free if the narration is already cached; otherwise respect the daily budget
        val narration = narrationService.getCachedNarration(poi)
            ?: if (isOverOptionalBudget()) {
                android.util.Log.d(TAG, "Daily optional AI budget reached; not enriching ${poi.name}")
                return poi
            } else {
                (narrationService.getNarration(poi) as? Result.Success)?.data
            }

        if (narration == null || narrationService.isLocalFallback(narration)) {
            return poi
        }

        val currentDesc = poi.description
        return poi.copy(
            fullDescription = narration.detailText,
            description = if (currentDesc.isNullOrBlank() || isAddressOnly(currentDesc)) {
                narration.summaryText
            } else {
                currentDesc
            }
        )
    }

    private suspend fun isOverOptionalBudget(): Boolean {
        val today = CostLimits.startOfToday()
        val aiSpendToday = usageTracker.costSince(today, APIService.XAI_API) +
            usageTracker.costSince(today, APIService.OPENAI_API)
        return aiSpendToday >= CostLimits.DAILY_OPTIONAL_AI_BUDGET_USD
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

    companion object {
        private const val TAG = "EnrichPOIDescription"
    }
}
