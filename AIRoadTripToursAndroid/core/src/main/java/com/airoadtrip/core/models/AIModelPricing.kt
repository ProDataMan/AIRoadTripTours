package com.airoadtrip.core.models

/**
 * Pricing configuration for AI models used in narration generation.
 *
 * Prices are in USD per million tokens (input/output). These are list prices and
 * must be checked against https://console.x.ai and https://openai.com/api/pricing
 * whenever a provider changes its rates - every cost report is computed from this table.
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
        /** Date the prices below were last checked against the provider price pages. */
        const val PRICES_LAST_VERIFIED = "2025-07"

        /**
         * Standard pricing configurations.
         *
         * Providers return dated model names (e.g. "grok-4-0709"), so lookups match the
         * longest key that prefixes the returned name.
         */
        val MODELS = mapOf(
            // xAI
            "grok-4" to AIModelPricing("grok-4", 3.00, 15.00),
            "grok-3" to AIModelPricing("grok-3", 3.00, 15.00),
            "grok-3-mini" to AIModelPricing("grok-3-mini", 0.30, 0.50),
            "grok-beta" to AIModelPricing("grok-beta", 5.00, 15.00),
            "grok-2-latest" to AIModelPricing("grok-2-latest", 5.00, 15.00),
            "grok-2-1212" to AIModelPricing("grok-2-1212", 2.00, 10.00),
            // OpenAI
            "gpt-4" to AIModelPricing("gpt-4", 30.00, 60.00),
            "gpt-4o" to AIModelPricing("gpt-4o", 2.50, 10.00),
            "gpt-4o-mini" to AIModelPricing("gpt-4o-mini", 0.15, 0.60)
        )

        /**
         * Pricing used when a model is not in [MODELS]. Deliberately the most expensive
         * xAI rate so unknown models are over- rather than under-reported.
         */
        val UNKNOWN_MODEL_PRICING = AIModelPricing("unknown", 5.00, 15.00)

        /**
         * Gets pricing for a specific model, matching dated variants by prefix.
         */
        fun getPricing(modelName: String): AIModelPricing {
            MODELS[modelName]?.let { return it }
            return MODELS.entries
                .filter { modelName.startsWith(it.key) }
                .maxByOrNull { it.key.length }
                ?.value
                ?: UNKNOWN_MODEL_PRICING
        }

        /**
         * Whether a model has a known price (false means costs for it are estimates).
         */
        fun isKnownModel(modelName: String): Boolean = getPricing(modelName) !== UNKNOWN_MODEL_PRICING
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
