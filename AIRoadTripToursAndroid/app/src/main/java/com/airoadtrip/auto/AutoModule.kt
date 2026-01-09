package com.airoadtrip.auto

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import com.airoadtrip.domain.usecase.GetActiveTourUseCase
import com.airoadtrip.domain.usecase.GetPOIsNearbyUseCase
import javax.inject.Singleton

/**
 * Hilt module for Android Auto dependencies.
 */
@Module
@InstallIn(SingletonComponent::class)
object AutoModule {

    @Provides
    @Singleton
    fun provideCarScreenFactory(
        getActiveTourUseCase: GetActiveTourUseCase,
        getPOIsNearbyUseCase: GetPOIsNearbyUseCase
    ): CarScreenFactory {
        return CarScreenFactory(
            getActiveTourUseCase = getActiveTourUseCase,
            getPOIsNearbyUseCase = getPOIsNearbyUseCase
        )
    }

    @Provides
    @Singleton
    fun provideCarSessionFactory(
        screenFactory: CarScreenFactory
    ): CarSessionFactory {
        return CarSessionFactory(screenFactory)
    }
}
