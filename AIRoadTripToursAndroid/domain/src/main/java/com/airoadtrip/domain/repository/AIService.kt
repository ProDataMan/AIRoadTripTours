package com.airoadtrip.domain.repository

import com.airoadtrip.core.models.AIGenerationResult
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.utils.Result

interface AIService {
    suspend fun generatePOIDescription(poi: POI): Result<String>
    suspend fun generatePOITeaser(poi: POI, maxLength: Int): Result<String>
    suspend fun generatePOISummary(
        poi: POI,
        distanceFromPrevious: Double?,
        distanceFromStart: Double?,
        sequenceNumber: Int
    ): Result<String>
    suspend fun generatePOINarration(poi: POI, context: AIContext, style: AIStyle): Result<String>
    suspend fun generateTourIntroduction(tourName: String?, pois: List<POI>, userInterests: List<String>?): Result<String>
    suspend fun generatePOIFacts(poi: POI, count: Int): Result<List<String>>

    // Cost-tracking versions that return token usage
    suspend fun generatePOISummaryWithUsage(
        poi: POI,
        distanceFromPrevious: Double?,
        distanceFromStart: Double?,
        sequenceNumber: Int
    ): Result<AIGenerationResult>

    suspend fun generatePOINarrationWithUsage(
        poi: POI,
        context: AIContext,
        style: AIStyle
    ): Result<AIGenerationResult>

    suspend fun generateCompletionWithUsage(
        prompt: String,
        maxTokens: Int = 1500
    ): Result<AIGenerationResult>

    /**
     * Completion with usage, attributed to a ledger operation and POI for cost reports.
     */
    suspend fun generateCompletionWithUsage(
        prompt: String,
        maxTokens: Int,
        operation: String,
        poiId: String?
    ): Result<AIGenerationResult> = generateCompletionWithUsage(prompt, maxTokens)
}

data class AIContext(
    val previousPOIs: List<POI>,
    val userInterests: List<String>?,
    val distanceFromPrevious: Double?
)

enum class AIStyle {
    CONVERSATIONAL,
    EDUCATIONAL,
    ENTERTAINING,
    BRIEF
}
