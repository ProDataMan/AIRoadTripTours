package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.POI
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.repository.AIContext
import com.airoadtrip.domain.repository.AIService
import com.airoadtrip.domain.repository.AIStyle
import javax.inject.Inject

/**
 * Use case for generating POI narration.
 */
class GenerateNarrationUseCase @Inject constructor(
    private val aiService: AIService
) {
    suspend operator fun invoke(
        poi: POI,
        previousPOIs: List<POI> = emptyList(),
        userInterests: List<String>? = null,
        distanceFromPrevious: Double? = null,
        style: AIStyle = AIStyle.EDUCATIONAL
    ): Result<String> {
        val context = AIContext(previousPOIs, userInterests, distanceFromPrevious)
        return aiService.generatePOINarration(poi, context, style)
    }
}
