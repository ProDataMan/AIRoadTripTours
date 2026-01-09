package com.airoadtrip.domain.repository

import com.airoadtrip.core.models.POI
import com.airoadtrip.core.utils.Result

interface AIService {
    suspend fun generatePOIDescription(poi: POI): Result<String>
    suspend fun generatePOITeaser(poi: POI, maxLength: Int): Result<String>
    suspend fun generatePOINarration(poi: POI, context: AIContext, style: AIStyle): Result<String>
    suspend fun generateTourIntroduction(tourName: String?, pois: List<POI>, userInterests: List<String>?): Result<String>
    suspend fun generatePOIFacts(poi: POI, count: Int): Result<List<String>>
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
