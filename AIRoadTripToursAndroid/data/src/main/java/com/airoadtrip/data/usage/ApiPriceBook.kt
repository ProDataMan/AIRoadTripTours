package com.airoadtrip.data.usage

import com.airoadtrip.core.models.APIService
import com.airoadtrip.core.models.APIServicePricing.GoogleMaps
import com.airoadtrip.core.models.APIServicePricing.TextToSpeech
import com.airoadtrip.core.models.UsageOperation

/**
 * Maps an outgoing HTTP request to the service, operation and list price it is billed at.
 *
 * Kept free of OkHttp types so it can be unit tested with plain strings.
 */
object ApiPriceBook {

    data class PricedCall(
        val service: APIService,
        val operation: String,
        val costUsd: Double,
        val requestCount: Int = 1
    )

    /**
     * Classifies a request.
     *
     * @param host Request host
     * @param path Request path
     * @param queryParam Lookup for query parameters
     * @return The priced call, or null for hosts whose cost is recorded elsewhere
     *   (AI providers and Google Cloud TTS record token/character cost themselves).
     */
    fun classify(host: String, path: String, queryParam: (String) -> String?): PricedCall? {
        return when {
            host == "maps.googleapis.com" -> classifyGoogleMaps(path, queryParam)
            host == "places.googleapis.com" -> PricedCall(
                APIService.PLACES_API,
                UsageOperation.PLACES_NEARBY,
                GoogleMaps.PLACE_SEARCH_PER_REQUEST
            )
            // Token/character-priced services record their own cost with usage details
            host == "texttospeech.googleapis.com" -> null
            host == "api.x.ai" || host == "api.openai.com" -> null
            host.endsWith("wikipedia.org") || host.endsWith("wikimedia.org") -> PricedCall(
                APIService.WIKIPEDIA, "wikipedia.api", 0.0
            )
            host == "api.yelp.com" -> PricedCall(APIService.YELP, "yelp.search", 0.0)
            host == "newsapi.org" -> PricedCall(APIService.NEWS_API, "news.search", 0.0)
            host == "api.open-meteo.com" -> PricedCall(APIService.OPEN_METEO, "weather.forecast", 0.0)
            else -> PricedCall(APIService.OTHER, host, 0.0)
        }
    }

    private fun classifyGoogleMaps(path: String, queryParam: (String) -> String?): PricedCall {
        return when {
            path.contains("/place/nearbysearch") -> PricedCall(
                APIService.PLACES_API, UsageOperation.PLACES_NEARBY, GoogleMaps.PLACE_SEARCH_PER_REQUEST
            )
            path.contains("/place/textsearch") -> PricedCall(
                APIService.PLACES_API, UsageOperation.PLACES_TEXT, GoogleMaps.PLACE_TEXT_SEARCH_PER_REQUEST
            )
            path.contains("/place/details") -> PricedCall(
                APIService.PLACES_API, UsageOperation.PLACES_DETAILS, GoogleMaps.PLACE_DETAILS_BASIC_PER_REQUEST
            )
            path.contains("/place/photo") -> PricedCall(
                APIService.PLACES_API, UsageOperation.PLACES_PHOTO, GoogleMaps.PLACE_PHOTO_PER_REQUEST
            )
            path.contains("/place/autocomplete") || path.contains("/place/queryautocomplete") -> PricedCall(
                APIService.PLACES_API, UsageOperation.PLACES_AUTOCOMPLETE, GoogleMaps.PLACE_AUTOCOMPLETE_PER_REQUEST
            )
            path.contains("/geocode") -> PricedCall(
                APIService.GEOCODING_API, UsageOperation.GEOCODING, GoogleMaps.GEOCODING_PER_REQUEST
            )
            path.contains("/directions") -> {
                // Requests with waypoints or traffic model are billed at the Advanced rate
                val advanced = !queryParam("waypoints").isNullOrBlank() ||
                    queryParam("departure_time") != null
                PricedCall(
                    APIService.DIRECTIONS_API,
                    UsageOperation.DIRECTIONS,
                    if (advanced) GoogleMaps.DIRECTIONS_ADVANCED_PER_REQUEST else GoogleMaps.DIRECTIONS_PER_REQUEST
                )
            }
            path.contains("/distancematrix") -> {
                val origins = queryParam("origins")?.split('|')?.size ?: 1
                val destinations = queryParam("destinations")?.split('|')?.size ?: 1
                val elements = origins * destinations
                PricedCall(
                    APIService.DISTANCE_MATRIX_API,
                    UsageOperation.DISTANCE_MATRIX,
                    elements * GoogleMaps.DISTANCE_MATRIX_PER_ELEMENT,
                    requestCount = elements
                )
            }
            else -> PricedCall(APIService.OTHER, "maps$path", 0.0)
        }
    }

    /**
     * Cost of synthesizing [characters] with Google Cloud TTS for the given voice name.
     */
    fun googleTtsCost(characters: Int, voiceName: String?): Double {
        val perChar = when {
            voiceName == null -> TextToSpeech.STANDARD_VOICES_PER_CHAR
            voiceName.contains("Neural2") -> TextToSpeech.NEURAL2_VOICES_PER_CHAR
            voiceName.contains("Wavenet") -> TextToSpeech.WAVENET_VOICES_PER_CHAR
            else -> TextToSpeech.STANDARD_VOICES_PER_CHAR
        }
        return characters * perChar
    }
}
