package com.airoadtrip.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.airoadtrip.core.models.POINarration
import java.util.Date

/**
 * Room entity for POI narrations with comprehensive cost tracking.
 * Stores AI-generated narration text and metadata for reuse across tours.
 */
@Entity(
    tableName = "poi_narrations",
    indices = [
        Index(value = ["poi_id"]),
        Index(value = ["generated_at"]),
        Index(value = ["last_used_at"])
    ]
)
data class POINarrationEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "poi_id")
    val poiId: String,

    @ColumnInfo(name = "poi_name")
    val poiName: String,

    // Narration content
    @ColumnInfo(name = "summary_text")
    val summaryText: String,

    @ColumnInfo(name = "detail_text")
    val detailText: String,

    // Audio URLs (if TTS is used)
    @ColumnInfo(name = "summary_audio_url")
    val summaryAudioURL: String? = null,

    @ColumnInfo(name = "detail_audio_url")
    val detailAudioURL: String? = null,

    // Usage tracking
    @ColumnInfo(name = "generated_at")
    val generatedAt: Long,

    @ColumnInfo(name = "last_used_at")
    val lastUsedAt: Long,

    @ColumnInfo(name = "usage_count")
    val usageCount: Int = 0,

    @ColumnInfo(name = "last_regenerated_at")
    val lastRegeneratedAt: Long,

    // Quality tracking
    @ColumnInfo(name = "inaccuracy_reports")
    val inaccuracyReports: Int = 0,

    @ColumnInfo(name = "user_rating")
    val userRating: Double? = null,

    @ColumnInfo(name = "version")
    val version: Int = 1,

    @ColumnInfo(name = "includes_unverified_facts")
    val includesUnverifiedFacts: Boolean = false,

    // AI Cost tracking (in USD)
    @ColumnInfo(name = "summary_cost")
    val summaryCost: Double = 0.0,

    @ColumnInfo(name = "detail_cost")
    val detailCost: Double = 0.0,

    @ColumnInfo(name = "model_used")
    val modelUsed: String? = null,

    // Token usage
    @ColumnInfo(name = "summary_input_tokens")
    val summaryInputTokens: Int = 0,

    @ColumnInfo(name = "summary_output_tokens")
    val summaryOutputTokens: Int = 0,

    @ColumnInfo(name = "detail_input_tokens")
    val detailInputTokens: Int = 0,

    @ColumnInfo(name = "detail_output_tokens")
    val detailOutputTokens: Int = 0,

    // Performance tracking
    @ColumnInfo(name = "generation_duration_seconds")
    val generationDurationSeconds: Double = 0.0,

    // Number of verified community facts folded into this version
    @ColumnInfo(name = "verified_facts_included", defaultValue = "0")
    val verifiedFactsIncluded: Int = 0
) {
    /**
     * Converts entity to domain model.
     */
    fun toDomain(): POINarration {
        return POINarration(
            id = id,
            poiId = poiId,
            poiName = poiName,
            summaryText = summaryText,
            detailText = detailText,
            summaryAudioURL = summaryAudioURL,
            detailAudioURL = detailAudioURL,
            generatedAt = Date(generatedAt),
            lastUsedAt = Date(lastUsedAt),
            usageCount = usageCount,
            lastRegeneratedAt = Date(lastRegeneratedAt),
            inaccuracyReports = inaccuracyReports,
            userRating = userRating,
            version = version,
            includesUnverifiedFacts = includesUnverifiedFacts,
            summaryCost = summaryCost,
            detailCost = detailCost,
            modelUsed = modelUsed,
            summaryInputTokens = summaryInputTokens,
            summaryOutputTokens = summaryOutputTokens,
            detailInputTokens = detailInputTokens,
            detailOutputTokens = detailOutputTokens,
            generationDurationSeconds = generationDurationSeconds,
            verifiedFactsIncluded = verifiedFactsIncluded
        )
    }

    companion object {
        /**
         * Converts domain model to entity.
         */
        fun fromDomain(narration: POINarration): POINarrationEntity {
            return POINarrationEntity(
                id = narration.id,
                poiId = narration.poiId,
                poiName = narration.poiName,
                summaryText = narration.summaryText,
                detailText = narration.detailText,
                summaryAudioURL = narration.summaryAudioURL,
                detailAudioURL = narration.detailAudioURL,
                generatedAt = narration.generatedAt.time,
                lastUsedAt = narration.lastUsedAt.time,
                usageCount = narration.usageCount,
                lastRegeneratedAt = narration.lastRegeneratedAt.time,
                inaccuracyReports = narration.inaccuracyReports,
                userRating = narration.userRating,
                version = narration.version,
                includesUnverifiedFacts = narration.includesUnverifiedFacts,
                summaryCost = narration.summaryCost,
                detailCost = narration.detailCost,
                modelUsed = narration.modelUsed,
                summaryInputTokens = narration.summaryInputTokens,
                summaryOutputTokens = narration.summaryOutputTokens,
                detailInputTokens = narration.detailInputTokens,
                detailOutputTokens = narration.detailOutputTokens,
                generationDurationSeconds = narration.generationDurationSeconds,
                verifiedFactsIncluded = narration.verifiedFactsIncluded
            )
        }
    }
}
