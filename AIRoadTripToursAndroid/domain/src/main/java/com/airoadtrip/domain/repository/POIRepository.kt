package com.airoadtrip.domain.repository

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.core.utils.Result

interface POIRepository {
    suspend fun getPOIsNear(
        location: Location,
        radius: Int,
        categories: Set<POICategory>?,
        strategy: CacheStrategy
    ): Result<List<POI>>

    suspend fun getPOIById(id: String): Result<POI>
}

enum class CacheStrategy {
    CacheFirst,
    NetworkOnly,
    CacheOnly,
    CacheThenNetwork
}
