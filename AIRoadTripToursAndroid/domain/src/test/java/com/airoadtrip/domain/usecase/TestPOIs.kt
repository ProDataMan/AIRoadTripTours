package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.POICategory

internal fun testPOI(id: String = "test_poi", category: POICategory = POICategory.ATTRACTION) = POI(
    id = id,
    name = "Test POI $id",
    category = category,
    location = Location(latitude = 37.7749, longitude = -122.4194),
    description = "Test description"
)
