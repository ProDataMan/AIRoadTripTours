package com.airoadtrip.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.airoadtrip.data.db.dao.POIDao
import com.airoadtrip.data.db.dao.TourDao
import com.airoadtrip.data.db.entity.POIEntity
import com.airoadtrip.data.db.entity.TourEntity

/**
 * Room database for the Air Road Trip Tours app.
 */
@Database(
    entities = [
        POIEntity::class,
        TourEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun poiDao(): POIDao
    abstract fun tourDao(): TourDao

    companion object {
        const val DATABASE_NAME = "airoadtrip_db"

        /**
         * Migration from version 1 to 2: Add tours table.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Create tours table
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tours (
                        id TEXT PRIMARY KEY NOT NULL,
                        name TEXT NOT NULL,
                        poi_ids TEXT NOT NULL,
                        user_interests TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        total_distance REAL,
                        estimated_duration INTEGER
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Migration from version 2 to 3: Add full_description and images to pois table.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Add full_description column to pois table
                database.execSQL("ALTER TABLE pois ADD COLUMN full_description TEXT")

                // Add images column to pois table
                database.execSQL("ALTER TABLE pois ADD COLUMN images TEXT NOT NULL DEFAULT '[]'")
            }
        }
    }
}
