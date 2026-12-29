package com.airoadtrip.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.airoadtrip.core.models.APIService
import com.airoadtrip.core.models.ApiUsageEvent
import com.airoadtrip.core.models.TourHistory

/**
 * Usage ledger row: one external API call or one cache hit.
 */
@Entity(
    tableName = "api_usage_events",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["service"]),
        Index(value = ["operation"]),
        Index(value = ["poi_id"]),
        Index(value = ["tour_run_id"])
    ]
)
data class ApiUsageEventEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long,

    @ColumnInfo(name = "service")
    val service: String,

    @ColumnInfo(name = "operation")
    val operation: String,

    @ColumnInfo(name = "cost_usd")
    val costUsd: Double,

    @ColumnInfo(name = "cache_hit")
    val cacheHit: Boolean,

    @ColumnInfo(name = "saved_usd")
    val savedUsd: Double,

    @ColumnInfo(name = "request_count")
    val requestCount: Int,

    @ColumnInfo(name = "input_tokens")
    val inputTokens: Int,

    @ColumnInfo(name = "output_tokens")
    val outputTokens: Int,

    @ColumnInfo(name = "characters")
    val characters: Int,

    @ColumnInfo(name = "model")
    val model: String?,

    @ColumnInfo(name = "poi_id")
    val poiId: String?,

    @ColumnInfo(name = "tour_id")
    val tourId: String?,

    @ColumnInfo(name = "tour_run_id")
    val tourRunId: String?,

    @ColumnInfo(name = "success")
    val success: Boolean,

    @ColumnInfo(name = "duration_ms")
    val durationMs: Long,

    @ColumnInfo(name = "detail")
    val detail: String?
) {
    fun toDomain(): ApiUsageEvent {
        return ApiUsageEvent(
            timestamp = timestamp,
            service = try {
                APIService.valueOf(service)
            } catch (e: IllegalArgumentException) {
                APIService.OTHER
            },
            operation = operation,
            costUsd = costUsd,
            cacheHit = cacheHit,
            savedUsd = savedUsd,
            requestCount = requestCount,
            inputTokens = inputTokens,
            outputTokens = outputTokens,
            characters = characters,
            model = model,
            poiId = poiId,
            tourId = tourId,
            tourRunId = tourRunId,
            success = success,
            durationMs = durationMs,
            detail = detail
        )
    }

    companion object {
        fun fromDomain(event: ApiUsageEvent): ApiUsageEventEntity {
            return ApiUsageEventEntity(
                timestamp = event.timestamp,
                service = event.service.name,
                operation = event.operation,
                costUsd = event.costUsd,
                cacheHit = event.cacheHit,
                savedUsd = event.savedUsd,
                requestCount = event.requestCount,
                inputTokens = event.inputTokens,
                outputTokens = event.outputTokens,
                characters = event.characters,
                model = event.model,
                poiId = event.poiId,
                tourId = event.tourId,
                tourRunId = event.tourRunId,
                success = event.success,
                durationMs = event.durationMs,
                detail = event.detail
            )
        }
    }
}

/**
 * Persistent cache of paid API responses.
 *
 * - AI completions, keyed by a hash of (model, prompt, max tokens): identical prompts
 *   (same tour introduction, same teaser) are answered here instead of paying again.
 * - Places searches, keyed by (area cell, radius, category): [responseText] holds the
 *   resulting POI IDs, whose details live in the pois table.
 *
 * [costUsd] is what the original call cost, reported as savings on every hit.
 */
@Entity(
    tableName = "api_response_cache",
    indices = [Index(value = ["created_at"])]
)
data class ApiResponseCacheEntity(
    @PrimaryKey
    @ColumnInfo(name = "cache_key")
    val cacheKey: String,

    @ColumnInfo(name = "operation")
    val operation: String,

    @ColumnInfo(name = "response_text")
    val responseText: String,

    @ColumnInfo(name = "model")
    val model: String?,

    @ColumnInfo(name = "cost_usd")
    val costUsd: Double,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "last_hit_at")
    val lastHitAt: Long,

    @ColumnInfo(name = "hit_count")
    val hitCount: Int
)

/**
 * One time a tour was driven: started, and either completed or stopped early.
 */
@Entity(
    tableName = "tour_runs",
    indices = [
        Index(value = ["tour_id"]),
        Index(value = ["started_at"])
    ]
)
data class TourRunEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "tour_id")
    val tourId: String,

    @ColumnInfo(name = "tour_name")
    val tourName: String,

    @ColumnInfo(name = "started_at")
    val startedAt: Long,

    @ColumnInfo(name = "ended_at")
    val endedAt: Long?,

    @ColumnInfo(name = "completed")
    val completed: Boolean,

    @ColumnInfo(name = "pois_total")
    val poisTotal: Int,

    @ColumnInfo(name = "pois_narrated")
    val poisNarrated: Int,

    @ColumnInfo(name = "distance_miles")
    val distanceMiles: Double
) {
    fun toDomain(): TourHistory {
        val durationMinutes = endedAt?.let { ((it - startedAt) / 60_000L).toInt() }
        return TourHistory(
            id = id,
            tourId = tourId,
            tourName = tourName,
            startedAt = startedAt,
            completedAt = if (completed) endedAt else null,
            endedAt = endedAt,
            duration = durationMinutes,
            distance = distanceMiles,
            poisVisited = poisNarrated,
            poisTotal = poisTotal
        )
    }
}
