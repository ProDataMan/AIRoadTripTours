package com.airoadtrip.data.di

import android.content.Context
import androidx.room.Room
import com.airoadtrip.data.db.AppDatabase
import com.airoadtrip.data.db.dao.POIDao
import com.airoadtrip.data.db.dao.POINarrationDao
import com.airoadtrip.data.db.dao.TourDao
import com.airoadtrip.data.db.dao.VehicleDao
import com.airoadtrip.data.db.dao.ApiUsageDao
import com.airoadtrip.data.db.dao.ApiResponseCacheDao
import com.airoadtrip.data.db.dao.TourRunDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module providing database dependencies.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6,
                AppDatabase.MIGRATION_6_7,
                AppDatabase.MIGRATION_7_8
            )
            .build()
    }

    @Provides
    @Singleton
    fun providePOIDao(database: AppDatabase): POIDao {
        return database.poiDao()
    }

    @Provides
    @Singleton
    fun provideTourDao(database: AppDatabase): TourDao {
        return database.tourDao()
    }

    @Provides
    @Singleton
    fun provideNarrationDao(database: AppDatabase): POINarrationDao {
        return database.narrationDao()
    }

    @Provides
    @Singleton
    fun provideVehicleDao(database: AppDatabase): VehicleDao {
        return database.vehicleDao()
    }

    @Provides
    @Singleton
    fun provideApiUsageDao(database: AppDatabase): ApiUsageDao {
        return database.apiUsageDao()
    }

    @Provides
    @Singleton
    fun provideApiResponseCacheDao(database: AppDatabase): ApiResponseCacheDao {
        return database.apiResponseCacheDao()
    }

    @Provides
    @Singleton
    fun provideTourRunDao(database: AppDatabase): TourRunDao {
        return database.tourRunDao()
    }
}
