package com.airoadtrip.data.ai.xai

import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * Retrofit interface for xAI (Grok) API.
 *
 * Base URL: https://api.x.ai/v1
 */
interface XAIApi {

    @POST("chat/completions")
    @Headers("Content-Type: application/json")
    suspend fun createChatCompletion(
        @Body request: XAIChatRequest
    ): XAIChatResponse
}
