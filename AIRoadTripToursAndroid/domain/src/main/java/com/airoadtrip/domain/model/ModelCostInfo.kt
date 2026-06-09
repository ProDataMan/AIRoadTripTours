package com.airoadtrip.domain.model

/**
 * Cost information aggregated by AI model.
 */
data class ModelCostInfo(
    val modelName: String,
    val narrationCount: Int,
    val totalCost: Double,
    val totalTokens: Int,
    val averageCost: Double
)
