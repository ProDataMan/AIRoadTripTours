package com.airoadtrip.data.config

/**
 * Configuration for AI and TTS service providers.
 *
 * Change these values to switch between different providers without code changes.
 */
object ServiceProviderConfig {

    /**
     * AI narration provider selection.
     */
    enum class AIProvider {
        OPENAI,   // OpenAI GPT-4
        XAI       // xAI Grok-4
    }

    /**
     * TTS provider selection.
     */
    enum class TTSProvider {
        GOOGLE_CLOUD,  // Google Cloud TTS
        OPENAI         // OpenAI TTS (future)
    }

    /**
     * Current AI provider.
     * Change this to switch between OpenAI and xAI.
     */
    const val CURRENT_AI_PROVIDER = "XAI"

    /**
     * Current TTS provider.
     * Change this to switch between Google Cloud TTS and others.
     */
    const val CURRENT_TTS_PROVIDER = "GOOGLE_CLOUD"

    /**
     * Gets the current AI provider from configuration.
     */
    fun getCurrentAIProvider(): AIProvider {
        return when (CURRENT_AI_PROVIDER.uppercase()) {
            "OPENAI" -> AIProvider.OPENAI
            "XAI" -> AIProvider.XAI
            else -> AIProvider.XAI // Default to xAI
        }
    }

    /**
     * Gets the current TTS provider from configuration.
     */
    fun getCurrentTTSProvider(): TTSProvider {
        return when (CURRENT_TTS_PROVIDER.uppercase()) {
            "GOOGLE_CLOUD", "GOOGLE" -> TTSProvider.GOOGLE_CLOUD
            "OPENAI" -> TTSProvider.OPENAI
            else -> TTSProvider.GOOGLE_CLOUD // Default to Google Cloud
        }
    }
}
