package com.airoadtrip.core.models

/**
 * Comprehensive pricing for all API services used in the app.
 *
 * Based on Google Maps Platform and xAI pricing as of 2025.
 * All prices in USD.
 */
object APIServicePricing {

    /**
     * Google Maps Platform pricing.
     * https://developers.google.com/maps/billing-and-pricing/pricing
     */
    object GoogleMaps {
        // Places API
        const val PLACE_SEARCH_PER_REQUEST = 0.032 // $32 per 1000 requests
        const val PLACE_DETAILS_BASIC_PER_REQUEST = 0.017 // $17 per 1000
        const val PLACE_DETAILS_CONTACT_PER_REQUEST = 0.003 // $3 per 1000
        const val PLACE_DETAILS_ATMOSPHERE_PER_REQUEST = 0.005 // $5 per 1000
        const val PLACE_PHOTO_PER_REQUEST = 0.007 // $7 per 1000

        // Geocoding API
        const val GEOCODING_PER_REQUEST = 0.005 // $5 per 1000
        const val REVERSE_GEOCODING_PER_REQUEST = 0.005 // $5 per 1000

        // Directions API
        const val DIRECTIONS_PER_REQUEST = 0.005 // $5 per 1000
        const val DIRECTIONS_ADVANCED_PER_REQUEST = 0.010 // $10 per 1000 (with waypoints)

        // Distance Matrix API
        const val DISTANCE_MATRIX_PER_ELEMENT = 0.005 // $5 per 1000 elements

        // Maps SDK
        const val DYNAMIC_MAPS_PER_LOAD = 0.007 // $7 per 1000 loads
        const val STATIC_MAPS_PER_REQUEST = 0.002 // $2 per 1000
    }

    /**
     * xAI API pricing (Grok models).
     * Prices per 1 million tokens.
     */
    object XAI {
        const val GROK_BETA_INPUT = 5.00 // $5 per 1M input tokens
        const val GROK_BETA_OUTPUT = 15.00 // $15 per 1M output tokens

        const val GROK_2_LATEST_INPUT = 5.00
        const val GROK_2_LATEST_OUTPUT = 15.00

        const val GROK_2_1212_INPUT = 2.00 // Cheaper model
        const val GROK_2_1212_OUTPUT = 10.00
    }

    /**
     * Text-to-Speech pricing (if using cloud TTS).
     * Using Google Cloud TTS as reference.
     */
    object TextToSpeech {
        const val STANDARD_VOICES_PER_CHAR = 0.000004 // $4 per 1M characters
        const val WAVENET_VOICES_PER_CHAR = 0.000016 // $16 per 1M characters
        const val NEURAL2_VOICES_PER_CHAR = 0.000016 // $16 per 1M characters

        // Local device TTS is free but quality varies
        const val LOCAL_TTS_COST = 0.0
    }

    /**
     * Storage costs (if using cloud storage for audio files).
     */
    object Storage {
        const val CLOUD_STORAGE_PER_GB_MONTH = 0.020 // $0.02 per GB/month
        const val NETWORK_EGRESS_PER_GB = 0.12 // $0.12 per GB
    }
}

/**
 * Cost tracking for a single API call or operation.
 */
data class APICallCost(
    val service: APIService,
    val operation: String, // e.g., "place_search", "geocoding", "ai_generation"
    val cost: Double, // in USD
    val timestamp: Long = System.currentTimeMillis(),
    val metadata: Map<String, String> = emptyMap() // Additional info (POI name, model used, etc.)
)

/**
 * Types of API services that incur costs.
 */
enum class APIService(val displayName: String) {
    PLACES_API("Google Places API"),
    GEOCODING_API("Google Geocoding API"),
    DIRECTIONS_API("Google Directions API"),
    MAPS_SDK("Google Maps SDK"),
    XAI_API("xAI Grok API"),
    TEXT_TO_SPEECH("Text-to-Speech"),
    CLOUD_STORAGE("Cloud Storage")
}

/**
 * Aggregated cost summary for analytics.
 */
data class CostSummary(
    val totalCost: Double,
    val placesApiCost: Double,
    val geocodingCost: Double,
    val directionsCost: Double,
    val mapsCost: Double,
    val aiCost: Double,
    val ttsCost: Double,
    val storageCost: Double,
    val periodStart: Long,
    val periodEnd: Long
) {
    val costByService: Map<APIService, Double>
        get() = mapOf(
            APIService.PLACES_API to placesApiCost,
            APIService.GEOCODING_API to geocodingCost,
            APIService.DIRECTIONS_API to directionsCost,
            APIService.MAPS_SDK to mapsCost,
            APIService.XAI_API to aiCost,
            APIService.TEXT_TO_SPEECH to ttsCost,
            APIService.CLOUD_STORAGE to storageCost
        )
}
