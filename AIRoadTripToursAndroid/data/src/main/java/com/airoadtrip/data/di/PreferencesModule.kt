package com.airoadtrip.data.di

import com.airoadtrip.data.preferences.PreferencesManagerImpl
import com.airoadtrip.domain.preferences.PreferencesManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module providing preferences dependencies.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class PreferencesModule {

    @Binds
    @Singleton
    abstract fun bindPreferencesManager(
        impl: PreferencesManagerImpl
    ): PreferencesManager
}
