package com.airoadtrip.data.di

import android.content.Context
import androidx.room.Room
import com.airoadtrip.data.db.AppDatabase
import com.airoadtrip.data.db.dao.POIDao
import com.airoadtrip.data.db.dao.TourDao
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
                AppDatabase.MIGRATION_2_3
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
}
