package com.airoadtrip.core.models

/**
 * Pricing configuration for AI models used in narration generation.
 *
 * Prices are in USD per million tokens (input/output).
 * Based on xAI pricing as of 2025.
 */
data class AIModelPricing(
    val modelName: String,
    val inputPricePerMillionTokens: Double,
    val outputPricePerMillionTokens: Double
) {
    /**
     * Calculates cost in USD for given token usage.
     */
    fun calculateCost(inputTokens: Int, outputTokens: Int): Double {
        val inputCost = inputTokens / 1_000_000.0 * inputPricePerMillionTokens
        val outputCost = outputTokens / 1_000_000.0 * outputPricePerMillionTokens
        return inputCost + outputCost
    }

    companion object {
        /**
         * Standard pricing configurations for xAI models.
         */
        val MODELS = mapOf(
            "grok-beta" to AIModelPricing(
                modelName = "grok-beta",
                inputPricePerMillionTokens = 5.00,  // $5 per 1M input tokens
                outputPricePerMillionTokens = 15.00 // $15 per 1M output tokens
            ),
            "grok-2-latest" to AIModelPricing(
                modelName = "grok-2-latest",
                inputPricePerMillionTokens = 5.00,
                outputPricePerMillionTokens = 15.00
            ),
            "grok-2-1212" to AIModelPricing(
                modelName = "grok-2-1212",
                inputPricePerMillionTokens = 2.00,  // Cheaper model
                outputPricePerMillionTokens = 10.00
            )
        )

        /**
         * Gets pricing for a specific model, returns grok-beta pricing as default.
         */
        fun getPricing(modelName: String): AIModelPricing {
            return MODELS[modelName] ?: MODELS["grok-beta"]!!
        }
    }
}

/**
 * Result from AI generation including token usage for cost calculation.
 */
data class AIGenerationResult(
    val text: String,
    val inputTokens: Int,
    val outputTokens: Int,
    val modelUsed: String,
    val durationSeconds: Double
) {
    /**
     * Calculates cost for this generation.
     */
    val cost: Double
        get() = AIModelPricing.getPricing(modelUsed).calculateCost(inputTokens, outputTokens)
}
