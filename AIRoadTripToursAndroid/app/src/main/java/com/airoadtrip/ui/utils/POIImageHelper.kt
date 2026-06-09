package com.airoadtrip.ui.utils

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.airoadtrip.core.models.POICategory

/**
 * Helper for POI image placeholders and caching.
 */
object POIImageHelper {

    /**
     * Returns the appropriate Material Icon for a POI category placeholder.
     */
    fun getPlaceholderIcon(category: POICategory): ImageVector {
        return when (category) {
            POICategory.RESTAURANT -> Icons.Default.Restaurant
            POICategory.CAFE -> Icons.Default.LocalCafe
            POICategory.ATTRACTION -> Icons.Default.Attractions
            POICategory.MUSEUM -> Icons.Default.Museum
            POICategory.PARK -> Icons.Default.Park
            POICategory.HISTORIC -> Icons.Default.AccountBalance
            POICategory.WATERFALL -> Icons.Default.WaterDrop
            POICategory.BEACH -> Icons.Default.BeachAccess
            POICategory.LAKE -> Icons.Default.WaterDrop
            POICategory.HIKING -> Icons.Default.Hiking
            POICategory.VIEWPOINT -> Icons.Default.Landscape
            POICategory.HOTEL -> Icons.Default.Hotel
            POICategory.LAUNDROMAT -> Icons.Default.LocalLaundryService
            POICategory.EV_CHARGER -> Icons.Default.EvStation
            POICategory.SHOPPING -> Icons.Default.ShoppingBag
            POICategory.ENTERTAINMENT -> Icons.Default.TheaterComedy
            POICategory.LANDMARK -> Icons.Default.AccountBalance
            POICategory.ART_GALLERY -> Icons.Default.Museum
            POICategory.ZOO -> Icons.Default.Pets
            POICategory.AQUARIUM -> Icons.Default.WaterDrop
            POICategory.THEME_PARK -> Icons.Default.Attractions
            POICategory.GOVERNMENT -> Icons.Default.AccountBalance
        }
    }

    /**
     * Returns the first available image URL from a POI, or null if none available.
     */
    fun getFirstImageUrl(poi: com.airoadtrip.core.models.POI): String? {
        // Check images list first
        if (poi.images.isNotEmpty()) {
            return poi.images.first()
        }

        // Fallback to enrichmentData imageUrl
        return poi.enrichmentData?.get("imageUrl") as? String
    }
}
