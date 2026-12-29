package com.airoadtrip.data.usage

import com.airoadtrip.core.models.AIModelPricing
import com.airoadtrip.core.models.APIService
import com.airoadtrip.core.models.UsageOperation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiPriceBookTest {

    private fun classify(host: String, path: String, params: Map<String, String> = emptyMap()) =
        ApiPriceBook.classify(host, path) { params[it] }

    @Test
    fun `nearby search is priced as places search`() {
        val call = classify("maps.googleapis.com", "/maps/api/place/nearbysearch/json")!!
        assertEquals(APIService.PLACES_API, call.service)
        assertEquals(UsageOperation.PLACES_NEARBY, call.operation)
        assertEquals(0.032, call.costUsd, 1e-9)
    }

    @Test
    fun `place photo is priced per photo`() {
        val call = classify("maps.googleapis.com", "/maps/api/place/photo")!!
        assertEquals(UsageOperation.PLACES_PHOTO, call.operation)
        assertEquals(0.007, call.costUsd, 1e-9)
    }

    @Test
    fun `directions with waypoints use advanced rate`() {
        val basic = classify("maps.googleapis.com", "/maps/api/directions/json")!!
        val advanced = classify("maps.googleapis.com", "/maps/api/directions/json", mapOf("waypoints" to "a|b"))!!
        assertEquals(0.005, basic.costUsd, 1e-9)
        assertEquals(0.010, advanced.costUsd, 1e-9)
    }

    @Test
    fun `distance matrix is priced per element`() {
        val call = classify(
            "maps.googleapis.com",
            "/maps/api/distancematrix/json",
            mapOf("origins" to "a|b", "destinations" to "c|d|e")
        )!!
        assertEquals(6, call.requestCount)
        assertEquals(0.030, call.costUsd, 1e-9)
    }

    @Test
    fun `ai and tts hosts are left to their services`() {
        assertNull(classify("api.x.ai", "/v1/chat/completions"))
        assertNull(classify("api.openai.com", "/v1/chat/completions"))
        assertNull(classify("texttospeech.googleapis.com", "/v1/text:synthesize"))
    }

    @Test
    fun `free sources are tracked at zero cost`() {
        val wiki = classify("en.wikipedia.org", "/w/api.php")!!
        assertEquals(APIService.WIKIPEDIA, wiki.service)
        assertEquals(0.0, wiki.costUsd, 0.0)
        assertFalse(wiki.service.isPaid)
    }

    @Test
    fun `dated model names use the base model price`() {
        val pricing = AIModelPricing.getPricing("grok-4-0709")
        assertEquals("grok-4", pricing.modelName)
        assertTrue(AIModelPricing.isKnownModel("grok-4-0709"))
        assertEquals("gpt-4o-mini", AIModelPricing.getPricing("gpt-4o-mini-2024-07-18").modelName)
    }

    @Test
    fun `unknown models are priced conservatively and flagged`() {
        assertFalse(AIModelPricing.isKnownModel("mystery-model"))
        assertEquals(AIModelPricing.UNKNOWN_MODEL_PRICING, AIModelPricing.getPricing("mystery-model"))
    }

    @Test
    fun `google tts cost depends on voice tier`() {
        assertEquals(0.016, ApiPriceBook.googleTtsCost(1000, "en-US-Neural2-C"), 1e-9)
        assertEquals(0.004, ApiPriceBook.googleTtsCost(1000, "en-US-Standard-A"), 1e-9)
    }
}
