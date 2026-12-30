package com.airoadtrip.data.di

import com.aallam.openai.client.OpenAI
import com.airoadtrip.data.BuildConfig
import com.airoadtrip.data.ai.OpenAIService
import com.airoadtrip.data.ai.xai.XAIApi
import com.airoadtrip.data.ai.xai.XAIService
import com.airoadtrip.data.config.ServiceProviderConfig
import com.airoadtrip.domain.repository.AIService
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Provider
import javax.inject.Singleton

/**
 * Hilt module for AI service dependencies.
 *
 * Supports multiple AI providers:
 * - OpenAI (GPT-4)
 * - xAI (Grok-4)
 *
 * Switch providers by changing ServiceProviderConfig.CURRENT_AI_PROVIDER
 */
@Module
@InstallIn(SingletonComponent::class)
object AIModule {

    /**
     * Provides OpenAI client (used when CURRENT_AI_PROVIDER = "OPENAI").
     */
    @Provides
    @Singleton
    fun provideOpenAIClient(): OpenAI {
        val apiKey = BuildConfig.OPENAI_API_KEY
        require(apiKey.isNotBlank()) {
            "OpenAI API key is required. Please add OPENAI_API_KEY to gradle.properties"
        }

        return OpenAI(token = apiKey)
    }

    /**
     * Provides xAI Retrofit API client (used when CURRENT_AI_PROVIDER = "XAI").
     */
    @Provides
    @Singleton
    fun provideXAIApi(
        okHttpClient: OkHttpClient,
        moshi: Moshi
    ): XAIApi {
        val xaiClient = okHttpClient.newBuilder()
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .addHeader("Authorization", "Bearer ${BuildConfig.XAI_API_KEY}")
                    .build()
                chain.proceed(request)
            }
            .build()

        return Retrofit.Builder()
            .baseUrl("https://api.x.ai/v1/")
            .client(xaiClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(XAIApi::class.java)
    }

    /**
     * Provides the configured AI service based on ServiceProviderConfig.
     *
     * Providers are injected lazily so only the selected one is constructed - the
     * OpenAI client requires OPENAI_API_KEY and would crash startup when xAI is used.
     */
    @Provides
    @Singleton
    fun provideAIService(
        openAIService: Provider<OpenAIService>,
        xaiService: Provider<XAIService>
    ): AIService {
        return when (ServiceProviderConfig.getCurrentAIProvider()) {
            ServiceProviderConfig.AIProvider.OPENAI -> openAIService.get()
            ServiceProviderConfig.AIProvider.XAI -> xaiService.get()
        }
    }
}
