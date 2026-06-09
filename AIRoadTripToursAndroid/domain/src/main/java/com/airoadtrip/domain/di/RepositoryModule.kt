package com.airoadtrip.domain.di

import com.airoadtrip.domain.manager.AudioTourManager
import com.airoadtrip.domain.manager.AudioTourManagerImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module for domain layer manager bindings.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAudioTourManager(
        impl: AudioTourManagerImpl
    ): AudioTourManager
}
