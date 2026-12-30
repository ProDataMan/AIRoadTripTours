package com.airoadtrip.data.di

import com.airoadtrip.data.service.AndroidTTSService
import com.airoadtrip.data.service.AudioTourServiceImpl
import com.airoadtrip.data.service.LocationServiceImpl
import com.airoadtrip.data.service.NavigationServiceImpl
import com.airoadtrip.data.service.RoutePOIDiscoveryServiceImpl
import com.airoadtrip.domain.service.AudioTourService
import com.airoadtrip.domain.service.LocationService
import com.airoadtrip.domain.service.NavigationService
import com.airoadtrip.domain.service.RoutePOIDiscoveryService
import com.airoadtrip.domain.service.TextToSpeechService
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import com.airoadtrip.data.usage.RoomUsageTracker
import com.airoadtrip.domain.service.UsageTracker
import javax.inject.Singleton

/**
 * Hilt module for providing service implementations.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class ServiceModule {

    @Binds
    @Singleton
    abstract fun bindLocationService(
        locationServiceImpl: LocationServiceImpl
    ): LocationService

    @Binds
    @Singleton
    abstract fun bindNavigationService(
        navigationServiceImpl: NavigationServiceImpl
    ): NavigationService

    @Binds
    @Singleton
    abstract fun bindRoutePOIDiscoveryService(
        routePOIDiscoveryServiceImpl: RoutePOIDiscoveryServiceImpl
    ): RoutePOIDiscoveryService

    @Binds
    @Singleton
    abstract fun bindTextToSpeechService(
        androidTTSService: AndroidTTSService
    ): TextToSpeechService

    @Binds
    @Singleton
    abstract fun bindAudioTourService(
        audioTourServiceImpl: AudioTourServiceImpl
    ): AudioTourService

    @Binds
    @Singleton
    abstract fun bindUsageTracker(
        roomUsageTracker: RoomUsageTracker
    ): UsageTracker
}
