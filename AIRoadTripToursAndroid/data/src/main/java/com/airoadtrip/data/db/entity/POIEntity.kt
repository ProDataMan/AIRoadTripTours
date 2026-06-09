package com.airoadtrip.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.core.models.POIRating
import com.airoadtrip.core.models.Location

/**
 * Room entity for POI.
 */
@Entity(tableName = "pois")
data class POIEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "category")
    val category: POICategory,

    @Embedded
    val location: Location,

    @ColumnInfo(name = "description")
    val description: String? = null,

    @ColumnInfo(name = "full_description")
    val fullDescription: String? = null,

    @ColumnInfo(name = "tags")
    val tags: List<String> = emptyList(),

    @ColumnInfo(name = "distance")
    val distance: Double? = null,

    @Embedded(prefix = "rating_")
    val rating: POIRating? = null,

    @ColumnInfo(name = "images")
    val images: List<String> = emptyList(),

    @ColumnInfo(name = "enrichment_data")
    val enrichmentData: Map<String, Any>? = null,

    @ColumnInfo(name = "cached_at")
    val cachedAt: Long = System.currentTimeMillis()
) {
    /**
     * Converts entity to domain model.
     */
    fun toDomain(): POI {
        return POI(
            id = id,
            name = name,
            category = category,
            location = location,
            description = description,
            tags = tags,
            distance = distance,
            rating = rating,
            images = images,
            fullDescription = fullDescription,
            enrichmentData = enrichmentData
        )
    }

    companion object {
        /**
         * Creates entity from domain model.
         */
        fun fromDomain(poi: POI): POIEntity {
            return POIEntity(
                id = poi.id,
                name = poi.name,
                category = poi.category,
                location = poi.location,
                description = poi.description,
                fullDescription = poi.fullDescription,
                tags = poi.tags,
                distance = poi.distance,
                rating = poi.rating,
                images = poi.images,
                enrichmentData = poi.enrichmentData
            )
        }
    }
}
