package com.airoadtrip.data.di

import com.airoadtrip.data.repository.NarrationRepositoryImpl
import com.airoadtrip.data.repository.POIRepositoryImpl
import com.airoadtrip.data.repository.TourRepositoryImpl
import com.airoadtrip.data.repository.UserProfileRepositoryImpl
import com.airoadtrip.data.repository.VehicleRepositoryImpl
import com.airoadtrip.domain.repository.NarrationRepository
import com.airoadtrip.domain.repository.POIRepository
import com.airoadtrip.domain.repository.TourRepository
import com.airoadtrip.domain.repository.UserProfileRepository
import com.airoadtrip.domain.repository.VehicleRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindTourRepository(tourRepositoryImpl: TourRepositoryImpl): TourRepository

    @Binds
    abstract fun bindPOIRepository(poiRepositoryImpl: POIRepositoryImpl): POIRepository

    @Binds
    abstract fun bindUserProfileRepository(userProfileRepositoryImpl: UserProfileRepositoryImpl): UserProfileRepository

    @Binds
    abstract fun bindVehicleRepository(vehicleRepositoryImpl: VehicleRepositoryImpl): VehicleRepository

    @Binds
    @Singleton
    abstract fun bindNarrationRepository(narrationRepositoryImpl: NarrationRepositoryImpl): NarrationRepository
}
