package com.airoadtrip.data.di

import com.airoadtrip.data.BuildConfig
import com.airoadtrip.data.config.ServiceProviderConfig
import com.airoadtrip.data.tts.google.GoogleTTSApi
import com.airoadtrip.data.tts.google.GoogleTTSService
import com.airoadtrip.domain.repository.TTSService
import com.squareup.moshi.Moshi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import com.airoadtrip.domain.service.UsageTracker
import javax.inject.Singleton

/**
 * Hilt module for TTS (Text-to-Speech) service dependencies.
 *
 * Supports multiple TTS providers:
 * - Google Cloud TTS
 * - OpenAI TTS (future)
 *
 * Switch providers by changing ServiceProviderConfig.CURRENT_TTS_PROVIDER
 */
@Module
@InstallIn(SingletonComponent::class)
object TTSModule {

    /**
     * Provides Google Cloud TTS API client.
     */
    @Provides
    @Singleton
    fun provideGoogleTTSApi(
        okHttpClient: OkHttpClient,
        moshi: Moshi
    ): GoogleTTSApi {
        return Retrofit.Builder()
            .baseUrl("https://texttospeech.googleapis.com/v1/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GoogleTTSApi::class.java)
    }

    /**
     * Provides the configured TTS service based on ServiceProviderConfig.
     */
    @Provides
    @Singleton
    fun provideTTSService(
        googleTTSApi: GoogleTTSApi,
        usageTracker: UsageTracker
    ): TTSService {
        return when (ServiceProviderConfig.getCurrentTTSProvider()) {
            ServiceProviderConfig.TTSProvider.GOOGLE_CLOUD -> {
                val apiKey = BuildConfig.GOOGLE_CLOUD_API_KEY
                require(apiKey.isNotBlank()) {
                    "Google Cloud API key is required. Please add GOOGLE_CLOUD_API_KEY to gradle.properties"
                }
                GoogleTTSService(googleTTSApi, apiKey, usageTracker)
            }
            ServiceProviderConfig.TTSProvider.OPENAI -> {
                // TODO: Implement OpenAI TTS when needed
                throw NotImplementedError("OpenAI TTS not yet implemented. Use GOOGLE_CLOUD provider.")
            }
        }
    }
}
