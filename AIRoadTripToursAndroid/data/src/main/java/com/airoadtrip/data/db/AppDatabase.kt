package com.airoadtrip.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.airoadtrip.data.db.dao.POIDao
import com.airoadtrip.data.db.dao.POINarrationDao
import com.airoadtrip.data.db.dao.TourDao
import com.airoadtrip.data.db.dao.UserContributedFactDao
import com.airoadtrip.data.db.dao.FactVoteDao
import com.airoadtrip.data.db.dao.VehicleDao
import com.airoadtrip.data.db.dao.ApiUsageDao
import com.airoadtrip.data.db.dao.ApiResponseCacheDao
import com.airoadtrip.data.db.dao.TourRunDao
import com.airoadtrip.data.db.entity.POIEntity
import com.airoadtrip.data.db.entity.POINarrationEntity
import com.airoadtrip.data.db.entity.TourEntity
import com.airoadtrip.data.db.entity.UserContributedFactEntity
import com.airoadtrip.data.db.entity.FactVoteEntity
import com.airoadtrip.data.db.entity.VehicleEntity
import com.airoadtrip.data.db.entity.ApiUsageEventEntity
import com.airoadtrip.data.db.entity.ApiResponseCacheEntity
import com.airoadtrip.data.db.entity.TourRunEntity

/**
 * Room database for the Air Road Trip Tours app.
 */
@Database(
    entities = [
        POIEntity::class,
        TourEntity::class,
        POINarrationEntity::class,
        UserContributedFactEntity::class,
        FactVoteEntity::class,
        VehicleEntity::class,
        ApiUsageEventEntity::class,
        ApiResponseCacheEntity::class,
        TourRunEntity::class
    ],
    version = 8,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun poiDao(): POIDao
    abstract fun tourDao(): TourDao
    abstract fun narrationDao(): POINarrationDao
    abstract fun userContributedFactDao(): UserContributedFactDao
    abstract fun factVoteDao(): FactVoteDao
    abstract fun vehicleDao(): VehicleDao
    abstract fun apiUsageDao(): ApiUsageDao
    abstract fun apiResponseCacheDao(): ApiResponseCacheDao
    abstract fun tourRunDao(): TourRunDao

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

        /**
         * Migration from version 3 to 4: Add rating fields to pois table.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Add rating fields to pois table (using rating_ prefix as in POIEntity)
                database.execSQL("ALTER TABLE pois ADD COLUMN rating_averageRating REAL")
                database.execSQL("ALTER TABLE pois ADD COLUMN rating_totalRatings INTEGER")
                database.execSQL("ALTER TABLE pois ADD COLUMN rating_priceLevel INTEGER")
            }
        }

        /**
         * Migration from version 4 to 5: Add poi_narrations table with cost tracking.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Create poi_narrations table with comprehensive cost tracking
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS poi_narrations (
                        id TEXT PRIMARY KEY NOT NULL,
                        poi_id TEXT NOT NULL,
                        poi_name TEXT NOT NULL,
                        summary_text TEXT NOT NULL,
                        detail_text TEXT NOT NULL,
                        summary_audio_url TEXT,
                        detail_audio_url TEXT,
                        generated_at INTEGER NOT NULL,
                        last_used_at INTEGER NOT NULL,
                        usage_count INTEGER NOT NULL DEFAULT 0,
                        last_regenerated_at INTEGER NOT NULL,
                        inaccuracy_reports INTEGER NOT NULL DEFAULT 0,
                        user_rating REAL,
                        version INTEGER NOT NULL DEFAULT 1,
                        includes_unverified_facts INTEGER NOT NULL DEFAULT 0,
                        summary_cost REAL NOT NULL DEFAULT 0.0,
                        detail_cost REAL NOT NULL DEFAULT 0.0,
                        model_used TEXT,
                        summary_input_tokens INTEGER NOT NULL DEFAULT 0,
                        summary_output_tokens INTEGER NOT NULL DEFAULT 0,
                        detail_input_tokens INTEGER NOT NULL DEFAULT 0,
                        detail_output_tokens INTEGER NOT NULL DEFAULT 0,
                        generation_duration_seconds REAL NOT NULL DEFAULT 0.0
                    )
                    """.trimIndent()
                )

                // Create indices for better query performance
                database.execSQL("CREATE INDEX IF NOT EXISTS index_poi_narrations_poi_id ON poi_narrations(poi_id)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_poi_narrations_generated_at ON poi_narrations(generated_at)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_poi_narrations_last_used_at ON poi_narrations(last_used_at)")
            }
        }

        /**
         * Migration from version 5 to 6: Add user-contributed facts and voting tables.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Create user_contributed_facts table
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS user_contributed_facts (
                        id TEXT PRIMARY KEY NOT NULL,
                        poi_id TEXT NOT NULL,
                        poi_name TEXT NOT NULL,
                        fact_text TEXT NOT NULL,
                        contributor_id TEXT NOT NULL,
                        contributor_name TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        upvotes INTEGER NOT NULL DEFAULT 0,
                        downvotes INTEGER NOT NULL DEFAULT 0,
                        is_verified INTEGER NOT NULL DEFAULT 0,
                        verified_at INTEGER,
                        verified_by TEXT,
                        source_url TEXT,
                        is_flagged INTEGER NOT NULL DEFAULT 0,
                        flagged_reason TEXT
                    )
                    """.trimIndent()
                )

                // Create indices for user_contributed_facts
                database.execSQL("CREATE INDEX IF NOT EXISTS index_poi_id ON user_contributed_facts(poi_id)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_contributor_id ON user_contributed_facts(contributor_id)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_created_at ON user_contributed_facts(created_at)")
                database.execSQL("CREATE INDEX IF NOT EXISTS idx_upvotes ON user_contributed_facts(upvotes)")
                database.execSQL("CREATE INDEX IF NOT EXISTS idx_verified ON user_contributed_facts(is_verified)")

                // Create fact_votes table
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fact_votes (
                        fact_id TEXT NOT NULL,
                        user_id TEXT NOT NULL,
                        vote_type TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        PRIMARY KEY (fact_id, user_id),
                        FOREIGN KEY (fact_id) REFERENCES user_contributed_facts(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )

                // Create indices for fact_votes
                database.execSQL("CREATE INDEX IF NOT EXISTS index_fact_votes_fact_id ON fact_votes(fact_id)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_fact_votes_user_id ON fact_votes(user_id)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_fact_votes_created_at ON fact_votes(created_at)")
            }
        }

        /**
         * Migration from version 6 to 7: Add vehicles table for EV management.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Create vehicles table
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vehicles (
                        id TEXT PRIMARY KEY NOT NULL,
                        make TEXT NOT NULL,
                        model TEXT NOT NULL,
                        year INTEGER NOT NULL,
                        battery_capacity_kwh REAL NOT NULL,
                        charging_ports TEXT NOT NULL,
                        estimated_range_miles REAL NOT NULL,
                        consumption_rate_kwh_per_mile REAL NOT NULL,
                        is_active INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )

                // Create indices for better query performance
                database.execSQL("CREATE INDEX IF NOT EXISTS index_vehicles_is_active ON vehicles(is_active)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_vehicles_make ON vehicles(make)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_vehicles_year ON vehicles(year)")
            }
        }
    
        /**
         * Migration from version 7 to 8: usage ledger, AI response cache, tour runs,
         * and verified-fact tracking on narrations.
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS api_usage_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        service TEXT NOT NULL,
                        operation TEXT NOT NULL,
                        cost_usd REAL NOT NULL,
                        cache_hit INTEGER NOT NULL,
                        saved_usd REAL NOT NULL,
                        request_count INTEGER NOT NULL,
                        input_tokens INTEGER NOT NULL,
                        output_tokens INTEGER NOT NULL,
                        characters INTEGER NOT NULL,
                        model TEXT,
                        poi_id TEXT,
                        tour_id TEXT,
                        tour_run_id TEXT,
                        success INTEGER NOT NULL,
                        duration_ms INTEGER NOT NULL,
                        detail TEXT
                    )
                    """.trimIndent()
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS index_api_usage_events_timestamp ON api_usage_events(timestamp)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_api_usage_events_service ON api_usage_events(service)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_api_usage_events_operation ON api_usage_events(operation)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_api_usage_events_poi_id ON api_usage_events(poi_id)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_api_usage_events_tour_run_id ON api_usage_events(tour_run_id)")

                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS api_response_cache (
                        cache_key TEXT PRIMARY KEY NOT NULL,
                        operation TEXT NOT NULL,
                        response_text TEXT NOT NULL,
                        model TEXT,
                        cost_usd REAL NOT NULL,
                        created_at INTEGER NOT NULL,
                        last_hit_at INTEGER NOT NULL,
                        hit_count INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS index_api_response_cache_created_at ON api_response_cache(created_at)")

                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tour_runs (
                        id TEXT PRIMARY KEY NOT NULL,
                        tour_id TEXT NOT NULL,
                        tour_name TEXT NOT NULL,
                        started_at INTEGER NOT NULL,
                        ended_at INTEGER,
                        completed INTEGER NOT NULL,
                        pois_total INTEGER NOT NULL,
                        pois_narrated INTEGER NOT NULL,
                        distance_miles REAL NOT NULL
                    )
                    """.trimIndent()
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS index_tour_runs_tour_id ON tour_runs(tour_id)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_tour_runs_started_at ON tour_runs(started_at)")

                database.execSQL("ALTER TABLE poi_narrations ADD COLUMN verified_facts_included INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
