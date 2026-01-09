package com.airoadtrip.data.tts.google

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * Retrofit interface for Google Cloud Text-to-Speech API.
 *
 * Base URL: https://texttospeech.googleapis.com/v1
 */
interface GoogleTTSApi {

    @POST("text:synthesize")
    @Headers("Content-Type: application/json")
    suspend fun synthesize(
        @Body request: GoogleTTSRequest,
        @Query("key") apiKey: String
    ): GoogleTTSResponse

    @GET("voices")
    suspend fun listVoices(
        @Query("key") apiKey: String,
        @Query("languageCode") languageCode: String? = null
    ): GoogleTTSListVoicesResponse
}
