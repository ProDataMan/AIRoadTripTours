package com.airoadtrip.domain.service

import android.util.Log
import com.airoadtrip.core.models.*
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.repository.AIService
import com.airoadtrip.domain.repository.NarrationContext
import com.airoadtrip.domain.repository.NarrationRepository
import javax.inject.Inject

/**
 * Service that manages narration caching and generation with community facts.
 *
 * Handles the logic for:
 * - Checking if cached narration exists
 * - Determining if regeneration is needed
 * - Including verified community facts
 * - Optionally including unverified facts
 */
class CachedNarrationService @Inject constructor(
    private val aiService: AIService,
    private val narrationRepository: NarrationRepository
) {
    companion object {
        private const val TAG = "CachedNarrationService"
    }

    data class UserPreferences(
        val includeUnverifiedFacts: Boolean,
        val userId: String
    )

    /**
     * Gets or generates narration for a POI with caching logic.
     */
    suspend fun getNarration(
        poi: POI,
        context: NarrationContext,
        userPreferences: UserPreferences
    ): Result<POINarration> {
        return try {
            // Get narration stats to determine if regeneration is needed
            val statsResult = narrationRepository.getNarrationStats(poi.id)
            val stats = when (statsResult) {
                is Result.Success -> statsResult.data
                is Result.Error -> return Result.Error(statsResult.exception)
                is Result.Loading -> return Result.Loading
            }

            // Check if we should use cached narration or regenerate
            val cached = stats.currentNarration
            if (cached != null && !stats.shouldRegenerate(userPreferences.includeUnverifiedFacts)) {
                Log.d(TAG, "Using cached narration for ${poi.name} (version ${cached.version}, used ${cached.usageCount} times)")

                // Record usage
                narrationRepository.recordNarrationUsage(cached.id)

                return Result.Success(cached)
            }

            // Generate new narration
            Log.d(TAG, "Generating new narration for ${poi.name}...")
            val newNarration = generateNarration(poi, context, stats, userPreferences)

            // Save to cache
            when (val saveResult = narrationRepository.saveNarration(newNarration)) {
                is Result.Error -> Log.e(TAG, "Failed to save narration", saveResult.exception)
                else -> Log.d(TAG, "Narration saved for ${poi.name}")
            }

            Result.Success(newNarration)

        } catch (e: Exception) {
            Log.e(TAG, "Failed to get narration for ${poi.name}", e)
            Result.Error(e)
        }
    }

    /**
     * Generates a tour summary narration for selected POIs.
     */
    suspend fun generateTourSummaryNarration(
        pois: List<POI>,
        tourName: String?,
        userInterests: List<String>,
        userPreferences: UserPreferences
    ) {
        Log.d(TAG, "Generating tour summary narration for ${pois.size} POI(s)...")

        // Generate summary for each POI and cache it
        pois.forEachIndexed { index, poi ->
            val context = NarrationContext(
                previousPOIs = if (index > 0) pois.subList(0, index) else emptyList(),
                userInterests = userInterests,
                distanceFromPrevious = if (index > 0) calculateDistance(pois[index - 1].location, poi.location) else null,
                sequenceNumber = index + 1
            )

            try {
                // Check if we have a cached summary
                val statsResult = narrationRepository.getNarrationStats(poi.id)
                if (statsResult is Result.Success) {
                    val stats = statsResult.data
                    val cached = stats.currentNarration
                    if (cached != null && cached.summaryText.isNotEmpty() &&
                        !stats.shouldRegenerate(userPreferences.includeUnverifiedFacts)) {
                        Log.d(TAG, "Using cached summary for ${poi.name}")
                        return@forEachIndexed
                    }
                }

                // Generate new summary
                val summaryResult = aiService.generatePOISummary(
                    poi = poi,
                    distanceFromPrevious = context.distanceFromPrevious,
                    distanceFromStart = null,
                    sequenceNumber = context.sequenceNumber
                )

                when (summaryResult) {
                    is Result.Success -> {
                        // Save summary narration
                        val narration = POINarration(
                            poiId = poi.id,
                            poiName = poi.name,
                            summaryText = summaryResult.data,
                            detailText = "" // Will be generated later if needed
                        )

                        narrationRepository.saveNarration(narration)
                        Log.d(TAG, "Summary narration saved for ${poi.name}")
                    }
                    is Result.Error -> {
                        Log.e(TAG, "Failed to generate summary for ${poi.name}", summaryResult.exception)
                    }
                    is Result.Loading -> { /* Ignore */ }
                }

            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate summary for ${poi.name}", e)
            }
        }
    }

    /**
     * Generates a new narration including community facts.
     */
    private suspend fun generateNarration(
        poi: POI,
        context: NarrationContext,
        stats: com.airoadtrip.domain.repository.NarrationStats,
        userPreferences: UserPreferences
    ): POINarration {
        val startTime = System.currentTimeMillis()

        // Get verified facts (always included)
        val verifiedFacts = when (val result = narrationRepository.getVerifiedFacts(poi.id)) {
            is Result.Success -> result.data
            else -> emptyList()
        }

        // Get unverified facts if user wants them
        val unverifiedFacts = if (userPreferences.includeUnverifiedFacts) {
            when (val result = narrationRepository.getFacts(poi.id, includeUnverified = true)) {
                is Result.Success -> result.data.filter { !it.isVerified }
                else -> emptyList()
            }
        } else {
            emptyList()
        }

        // Build narration prompt with community facts
        val factsContext = buildFactsContext(verifiedFacts, unverifiedFacts)

        // Generate summary with usage tracking
        val summaryResult = when (val result = aiService.generatePOISummaryWithUsage(
            poi = poi,
            distanceFromPrevious = context.distanceFromPrevious,
            distanceFromStart = null,
            sequenceNumber = context.sequenceNumber
        )) {
            is Result.Success -> result.data
            is Result.Error -> throw result.exception
            is Result.Loading -> throw IllegalStateException("Unexpected loading state")
        }

        // Generate detailed narration with community facts
        val detailPrompt = buildDetailPromptWithFacts(poi, context, factsContext)
        val detailResult = when (val result = aiService.generateCompletionWithUsage(
            prompt = detailPrompt,
            maxTokens = 1500
        )) {
            is Result.Success -> result.data
            is Result.Error -> throw result.exception
            is Result.Loading -> throw IllegalStateException("Unexpected loading state")
        }

        val endTime = System.currentTimeMillis()
        val durationSeconds = (endTime - startTime) / 1000.0

        // Calculate costs
        val summaryCost = summaryResult.cost
        val detailCost = detailResult.cost

        // Create narration record with cost tracking
        val version = (stats.currentNarration?.version ?: 0) + 1
        return POINarration(
            poiId = poi.id,
            poiName = poi.name,
            summaryText = summaryResult.text,
            detailText = detailResult.text,
            version = version,
            includesUnverifiedFacts = unverifiedFacts.isNotEmpty(),
            summaryCost = summaryCost,
            detailCost = detailCost,
            modelUsed = summaryResult.modelUsed,
            summaryInputTokens = summaryResult.inputTokens,
            summaryOutputTokens = summaryResult.outputTokens,
            detailInputTokens = detailResult.inputTokens,
            detailOutputTokens = detailResult.outputTokens,
            generationDurationSeconds = durationSeconds
        ).also {
            Log.d(TAG, "Generated narration for ${poi.name}: " +
                    "Summary cost: $${"%.4f".format(summaryCost)}, " +
                    "Detail cost: $${"%.4f".format(detailCost)}, " +
                    "Total: $${"%.4f".format(it.totalCost)}, " +
                    "Duration: ${"%.2f".format(durationSeconds)}s")
        }
    }

    /**
     * Builds context string from community facts.
     */
    private fun buildFactsContext(
        verified: List<UserContributedFact>,
        unverified: List<UserContributedFact>
    ): String {
        var context = ""

        if (verified.isNotEmpty()) {
            context += "\n\nVerified Community Facts (10+ upvotes):\n"
            verified.sortedByDescending { it.score }.forEachIndexed { index, fact ->
                context += "${index + 1}. ${fact.factText}"
                fact.source?.let { context += " (Source: $it)" }
                context += " [Score: ${fact.score}]\n"
            }
        }

        if (unverified.isNotEmpty()) {
            context += "\n\nRecent Community Contributions (not yet verified):\n"
            unverified.sortedByDescending { it.score }.take(5).forEachIndexed { index, fact ->
                context += "${index + 1}. ${fact.factText}"
                fact.source?.let { context += " (Source: $it)" }
                context += "\n"
            }
        }

        return context
    }

    /**
     * Builds narration prompt including community facts.
     */
    private fun buildDetailPromptWithFacts(
        poi: POI,
        context: NarrationContext,
        factsContext: String
    ): String {
        var prompt = "Generate a detailed, engaging narration for ${poi.name}."

        poi.description?.let { prompt += "\n\nDescription: $it" }

        prompt += "\n\nCategory: ${poi.category.displayName}"

        if (context.userInterests.isNotEmpty()) {
            val interests = context.userInterests.joinToString(", ")
            prompt += "\n\nUser interests: $interests"
        }

        if (factsContext.isNotEmpty()) {
            prompt += "\n\nPlease incorporate these community-contributed facts:"
            prompt += factsContext
        }

        prompt += "\n\nCreate a 2-5 minute narration that is informative, engaging, and includes the verified community facts naturally within the narrative. For unverified facts, mention them as \"some visitors have noted\" or \"according to recent reports\" to indicate they are not yet fully verified."

        return prompt
    }

    /**
     * Generates detail narration using AI service.
     */
    private suspend fun generateDetailWithFacts(prompt: String): Result<String> {
        // Use AI service to generate narration with custom prompt
        // This would need to be added to AIService interface
        // For now, using a simplified approach
        return Result.Success(prompt) // Placeholder - implement actual AI call
    }

    /**
     * Calculates distance in miles between two locations.
     */
    private fun calculateDistance(from: Location, to: Location): Double {
        val earthRadius = 3958.8 // Earth radius in miles

        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val deltaLat = Math.toRadians(to.latitude - from.latitude)
        val deltaLon = Math.toRadians(to.longitude - from.longitude)

        val a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2) +
                Math.cos(lat1) * Math.cos(lat2) *
                Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2)

        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))

        return earthRadius * c
    }
}
