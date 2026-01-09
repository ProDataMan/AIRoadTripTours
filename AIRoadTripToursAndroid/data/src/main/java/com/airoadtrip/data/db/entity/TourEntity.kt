package com.airoadtrip.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.Tour
import com.airoadtrip.core.models.UserInterest

/**
 * Room entity for Tour persistence.
 */
@Entity(tableName = "tours")
data class TourEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "poi_ids")
    val poiIds: List<String>, // Store POI IDs, POIs fetched separately

    @ColumnInfo(name = "user_interests")
    val userInterests: List<String>, // Store as string list

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "total_distance")
    val totalDistance: Double? = null,

    @ColumnInfo(name = "estimated_duration")
    val estimatedDuration: Int? = null
) {
    /**
     * Converts entity to domain model.
     * Requires POIs to be provided separately from POI repository.
     */
    fun toDomain(pois: List<POI>): Tour {
        val interestSet = userInterests.mapNotNull { interestName ->
            try {
                UserInterest.valueOf(interestName)
            } catch (e: IllegalArgumentException) {
                null
            }
        }.toSet()

        return Tour(
            id = id,
            name = name,
            pois = pois,
            userInterests = interestSet,
            createdAt = createdAt,
            totalDistance = totalDistance,
            estimatedDuration = estimatedDuration
        )
    }

    companion object {
        /**
         * Creates entity from domain model.
         */
        fun fromDomain(tour: Tour): TourEntity {
            return TourEntity(
                id = tour.id,
                name = tour.name,
                poiIds = tour.pois.map { it.id },
                userInterests = tour.userInterests.map { it.name },
                createdAt = tour.createdAt,
                totalDistance = tour.totalDistance,
                estimatedDuration = tour.estimatedDuration
            )
        }
    }
}
