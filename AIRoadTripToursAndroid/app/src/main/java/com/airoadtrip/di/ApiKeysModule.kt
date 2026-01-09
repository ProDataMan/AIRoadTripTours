package com.airoadtrip.di

import com.airoadtrip.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Named

@Module
@InstallIn(SingletonComponent::class)
object ApiKeysModule {

    @Provides
    @Named("openai_api_key")
    fun provideOpenAiApiKey(): String = BuildConfig.OPENAI_API_KEY
}
