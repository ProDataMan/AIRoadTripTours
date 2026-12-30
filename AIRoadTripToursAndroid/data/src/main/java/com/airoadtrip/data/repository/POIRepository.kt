package com.airoadtrip.data.repository

import android.util.Log
import com.airoadtrip.core.models.APIService
import com.airoadtrip.core.models.APIServicePricing
import com.airoadtrip.core.models.ApiUsageEvent
import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.core.models.POIRating
import com.airoadtrip.core.models.UsageOperation
import com.airoadtrip.core.utils.Result
import com.airoadtrip.data.BuildConfig
import com.airoadtrip.data.api.*
import com.airoadtrip.data.cache.*
import com.airoadtrip.data.db.dao.ApiResponseCacheDao
import com.airoadtrip.data.db.dao.POIDao
import com.airoadtrip.data.db.entity.ApiResponseCacheEntity
import com.airoadtrip.data.db.entity.POIEntity
import com.airoadtrip.domain.repository.CacheStrategy
import com.airoadtrip.domain.repository.POIRepository
import com.airoadtrip.domain.service.UsageTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class POIRepositoryImpl @Inject constructor(
    private val wikipediaApi: WikipediaApi,
    private val yelpApi: YelpApi,
    private val newsApi: NewsApi,
    private val placesApi: GooglePlacesApi,
    private val poiDao: POIDao,
    private val memoryCache: MemoryCache,
    private val enrichPOIDescriptionUseCase: com.airoadtrip.domain.usecase.EnrichPOIDescriptionUseCase,
    private val fetchWikipediaCommonsImagesUseCase: com.airoadtrip.data.usecase.FetchWikipediaCommonsImagesUseCase,
    private val responseCacheDao: ApiResponseCacheDao,
    private val usageTracker: UsageTracker
) : POIRepository {

    /**
     * Finds POIs near a location.
     *
     * Places searches are cached per (area cell, radius, category) for 30 days - the
     * longest Google allows - so revisiting an area, nudging the map, or adding one
     * category only pays for searches that haven't been done yet. Wikipedia (free) is
     * cached the same way to keep searches fast.
     */
    override suspend fun getPOIsNear(
        location: Location,
        radius: Int,
        categories: Set<POICategory>?,
        strategy: CacheStrategy
    ): Result<List<POI>> = withContext(Dispatchers.IO) {
        val requested = categories?.takeIf { it.isNotEmpty() }?.toList() ?: DEFAULT_CATEGORIES
        val allowCache = strategy != CacheStrategy.NetworkOnly
        val allowNetwork = strategy != CacheStrategy.CacheOnly

        val allPOIs = mutableListOf<POI>()
        var networkError: Exception? = null

        for (category in requested) {
            val key = searchCacheKey(location, radius, category.name)
            val cached = if (allowCache) cachedSearch(key) else null
            if (cached != null) {
                recordSearchCacheHit(APIServicePricing.GoogleMaps.PLACE_SEARCH_PER_REQUEST)
                allPOIs.addAll(cached)
                continue
            }
            if (!allowNetwork) continue

            when (val result = fetchFromGooglePlaces(location, radius, category)) {
                is Result.Success -> allPOIs.addAll(
                    storeSearch(key, UsageOperation.PLACES_NEARBY, result.data, APIServicePricing.GoogleMaps.PLACE_SEARCH_PER_REQUEST)
                )
                is Result.Error -> networkError = result.exception
                is Result.Loading -> Unit
            }
            // Rate limiting: delay between requests to avoid API throttling
            delay(150)
        }

        // Also fetch from Wikipedia (free) for additional attractions
        val wikiKey = searchCacheKey(location, radius, WIKIPEDIA_SEARCH)
        val wikiCached = if (allowCache) cachedSearch(wikiKey) else null
        if (wikiCached != null) {
            allPOIs.addAll(wikiCached)
        } else if (allowNetwork) {
            val wikipediaResult = fetchFromWikipedia(location, radius)
            if (wikipediaResult is Result.Success) {
                allPOIs.addAll(storeSearch(wikiKey, "wikipedia.geosearch", wikipediaResult.data, 0.0))
            }
        }

        if (allPOIs.isEmpty()) {
            return@withContext Result.error(networkError ?: Exception("No POIs found nearby"))
        }

        // Distances are relative to this search, not the one that filled the cache.
        // No AI enrichment here: descriptions are generated lazily when a POI's detail
        // is opened (see getPOIById), not for every search result.
        val unique = removeDuplicates(allPOIs.distinctBy { it.id })
            .map { it.copy(distance = location.distanceTo(it.location)) }
        Result.Success(unique)
    }

    /**
     * Gets a POI by ID, enriching its description on first view.
     *
     * Enrichment reuses the POI's cached tour narration (one AI call per POI, shared with
     * tours), and the enriched POI is persisted so it is never paid for twice.
     */
    override suspend fun getPOIById(id: String): Result<POI> = withContext(Dispatchers.IO) {
        val cacheKey = CacheKeyBuilder.poiById(id)

        val poi = memoryCache.get<POI>(cacheKey)
            ?: try {
                poiDao.getById(id)?.toDomain()
            } catch (e: Exception) {
                Log.e(TAG, "Error fetching POI from disk", e)
                null
            }
            ?: return@withContext Result.error(Exception("POI not found: $id"))

        val enriched = enrichPOIDescriptionUseCase(poi)
        if (enriched != poi) {
            try {
                poiDao.insert(POIEntity.fromDomain(enriched))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to persist enriched POI", e)
            }
        }
        memoryCache.put(cacheKey, enriched)
        Result.Success(enriched)
    }

    /**
     * Removes duplicate POIs based on location proximity and name similarity.
     */
    private fun removeDuplicates(pois: List<POI>): List<POI> {
        val unique = mutableListOf<POI>()

        for (poi in pois) {
            val isDuplicate = unique.any { existing ->
                // Consider duplicates if within 50 meters and same name
                val distance = existing.location.distanceTo(poi.location)
                distance < 0.031 && // 50 meters in miles
                existing.name.equals(poi.name, ignoreCase = true)
            }

            if (!isDuplicate) {
                unique.add(poi)
            }
        }

        return unique
    }

    private suspend fun fetchFromWikipedia(
        location: Location,
        radius: Int
    ): Result<List<POI>> {
        return try {
            val coordinates = "${location.latitude}|${location.longitude}"
            val response = wikipediaApi.searchNearby(
                coordinates = coordinates,
                radius = radius,
                limit = 10
            )

            val geoResults = response.query?.geosearch ?: emptyList()
            if (geoResults.isEmpty()) {
                return Result.error(Exception("No Wikipedia results found"))
            }

            val pageIds = geoResults.joinToString("|") { it.pageId.toString() }
            val pagesResponse = wikipediaApi.getPages(pageIds = pageIds)
            val pages = pagesResponse.query?.pages?.values ?: emptyList()

            val pois = pages.mapNotNull { page ->
                val geoResult = geoResults.find { it.pageId == page.pageId } ?: return@mapNotNull null

                // Categorize based on title and content
                val category = categorizeWikipediaPage(page.title, page.extract)

                // Extract image URL from thumbnail or original
                val imageUrl = page.thumbnail?.source ?: page.original?.source
                val imageUrls = if (imageUrl != null) listOf(imageUrl) else emptyList()

                POI(
                    id = "wiki_${page.pageId}",
                    name = page.title,
                    category = category,
                    location = Location(geoResult.lat, geoResult.lon),
                    description = page.extract,
                    tags = listOf("wikipedia"),
                    distance = location.distanceTo(Location(geoResult.lat, geoResult.lon)),
                    images = imageUrls, // Store image URLs in images list
                    enrichmentData = buildMap {
                        put("source", "wikipedia")
                        imageUrl?.let { put("imageUrl", it) }
                        put("pageId", page.pageId)
                    }
                )
            }

            Result.Success(pois)
        } catch (e: Exception) {
            Log.e(TAG, "Wikipedia API error", e)
            Result.error(Exception("Wikipedia API failed: ${e.message}", e))
        }
    }

    private suspend fun fetchFromYelp(
        location: Location,
        radius: Int,
        category: POICategory?
    ): Result<List<POI>> {
        return try {
            val yelpCategory = mapCategoryToYelp(category)
            val response = yelpApi.searchBusinesses(
                latitude = location.latitude,
                longitude = location.longitude,
                categories = yelpCategory,
                radius = radius,
                authorization = "Bearer ${BuildConfig.YELP_API_KEY}"
            )

            val pois = response.businesses.map { business ->
                val imageUrls = business.imageUrl?.let { listOf(it) } ?: emptyList()

                POI(
                    id = "yelp_${business.id}",
                    name = business.name,
                    category = mapYelpToCategory(business.categories),
                    location = Location(
                        business.coordinates?.latitude ?: location.latitude,
                        business.coordinates?.longitude ?: location.longitude
                    ),
                    description = business.location?.formattedAddress(),
                    tags = business.categories?.map { it.title } ?: emptyList(),
                    distance = business.distance?.times(0.000621371), // meters to miles
                    images = imageUrls, // Store image URLs in images list
                    enrichmentData = buildMap {
                        put("source", "yelp")
                        business.imageUrl?.let { put("imageUrl", it) }
                        business.rating?.let { put("rating", it) }
                        business.reviewCount?.let { put("reviewCount", it) }
                        business.price?.let { put("price", it) }
                    }
                )
            }

            Result.Success(pois)
        } catch (e: Exception) {
            Log.e(TAG, "Yelp API error", e)
            Result.error(Exception("Yelp API failed: ${e.message}", e))
        }
    }

    private suspend fun fetchFromGooglePlaces(
        location: Location,
        radius: Int,
        category: POICategory?
    ): Result<List<POI>> {
        return try {
            val locationString = "${location.latitude},${location.longitude}"
            val placeType = mapCategoryToGooglePlaces(category)

            val response = placesApi.searchNearby(
                location = locationString,
                radius = radius,
                type = placeType,
                key = GOOGLE_PLACES_API_KEY
            )

            if (response.status != "OK" && response.status != "ZERO_RESULTS") {
                return Result.error(Exception("Google Places API error: ${response.errorMessage}"))
            }

            val pois = (response.results ?: emptyList()).map { place ->
                val poiLocation = Location(
                    place.geometry?.location?.lat ?: location.latitude,
                    place.geometry?.location?.lng ?: location.longitude
                )

                // Create POIRating from Google Places data
                val poiRating = if (place.rating != null && place.userRatingsTotal != null) {
                    POIRating(
                        averageRating = place.rating,
                        totalRatings = place.userRatingsTotal,
                        priceLevel = place.priceLevel
                    )
                } else null

                // Create POI with basic info first
                val basicPoi = POI(
                    id = "google_${place.placeId}",
                    name = place.name,
                    category = mapGooglePlacesToCategory(place.types),
                    location = poiLocation,
                    description = place.formattedAddress,
                    tags = place.types ?: emptyList(),
                    distance = location.distanceTo(poiLocation),
                    rating = poiRating,
                    images = emptyList(), // Will be populated below
                    enrichmentData = buildMap {
                        put("source", "google_places")
                        put("placeId", place.placeId)
                        place.rating?.let { put("rating", it) }
                        place.userRatingsTotal?.let { put("userRatingsTotal", it) }
                    }
                )

                // Try Wikipedia Commons first (FREE)
                val wikipediaImages = try {
                    fetchWikipediaCommonsImagesUseCase(basicPoi, limit = 5)
                } catch (e: Exception) {
                    Log.w(TAG, "Wikipedia Commons fetch failed for ${place.name}", e)
                    emptyList()
                }

                // Use Wikipedia Commons images if available, otherwise fallback to Google Places (PAID)
                val imageUrls = if (wikipediaImages.isNotEmpty()) {
                    Log.d(TAG, "✅ Using ${wikipediaImages.size} Wikipedia Commons images for ${place.name}")
                    wikipediaImages
                } else {
                    val googleImages = place.photos?.take(5)?.map { photo ->
                        photo.getPhotoUrl(GOOGLE_PLACES_API_KEY, maxWidth = 800)
                    } ?: emptyList()

                    if (googleImages.isNotEmpty()) {
                        Log.d(TAG, "💰 Using ${googleImages.size} Google Places images for ${place.name} (Wikipedia unavailable)")
                    }
                    googleImages
                }

                // Return POI with prioritized images
                basicPoi.copy(
                    images = imageUrls,
                    enrichmentData = (basicPoi.enrichmentData ?: emptyMap()) + buildMap {
                        if (imageUrls.isNotEmpty()) {
                            put("imageUrl", imageUrls.first())
                            put("imageSource", if (wikipediaImages.isNotEmpty()) "wikipedia" else "google_places")
                        }
                    }
                )
            }

            Result.Success(pois)
        } catch (e: Exception) {
            Log.e(TAG, "Google Places API error", e)
            Result.error(Exception("Google Places API failed: ${e.message}", e))
        }
    }

    /**
     * Returns a cached search result (memory, then disk), or null on a miss.
     */
    private suspend fun cachedSearch(key: String): List<POI>? {
        memoryCache.get<List<POI>>(key)?.let { return it }

        return try {
            val now = System.currentTimeMillis()
            val entry = responseCacheDao.get(key, minCreatedAt = now - SEARCH_CACHE_TTL_MILLIS) ?: return null
            val ids = entry.responseText.split(ID_SEPARATOR).filter { it.isNotBlank() }
            val pois = ids.mapNotNull { id -> poiDao.getById(id)?.toDomain() }

            // POI rows were evicted; treat as a miss so results stay complete
            if (ids.isNotEmpty() && pois.size < ids.size / 2) return null

            responseCacheDao.recordHit(key, now)
            memoryCache.put(key, pois)
            pois
        } catch (e: Exception) {
            Log.e(TAG, "Search cache read failed", e)
            null
        }
    }

    /**
     * Persists a search result and returns the POIs merged with any earlier enrichment.
     */
    private suspend fun storeSearch(
        key: String,
        operation: String,
        pois: List<POI>,
        costUsd: Double
    ): List<POI> {
        return try {
            // Keep descriptions enriched on an earlier visit instead of overwriting them
            val merged = pois.map { poi ->
                val existing = poiDao.getById(poi.id)
                if (existing?.fullDescription != null && poi.fullDescription == null) {
                    poi.copy(fullDescription = existing.fullDescription, description = existing.description ?: poi.description)
                } else {
                    poi
                }
            }
            poiDao.insertAll(merged.map { POIEntity.fromDomain(it) })

            val now = System.currentTimeMillis()
            responseCacheDao.put(
                ApiResponseCacheEntity(
                    cacheKey = key,
                    operation = operation,
                    responseText = merged.joinToString(ID_SEPARATOR) { it.id },
                    model = null,
                    costUsd = costUsd,
                    createdAt = now,
                    lastHitAt = now,
                    hitCount = 0
                )
            )
            memoryCache.put(key, merged)
            merged
        } catch (e: Exception) {
            Log.e(TAG, "Failed to cache search results", e)
            pois
        }
    }

    private fun recordSearchCacheHit(savedUsd: Double) {
        usageTracker.record(
            ApiUsageEvent(
                service = APIService.PLACES_API,
                operation = UsageOperation.PLACES_NEARBY,
                cacheHit = true,
                savedUsd = savedUsd,
                detail = UsageOperation.CACHE_POI_SEARCH
            )
        )
    }

    /**
     * Cache key for one search: ~1 km area cell, radius rounded to the kilometer, category.
     */
    private fun searchCacheKey(location: Location, radius: Int, category: String): String {
        return "places:${"%.2f".format(location.latitude)},${"%.2f".format(location.longitude)}:" +
            "r${(radius + 500) / 1000}:$category"
    }

    private fun mapCategoryToYelp(category: POICategory?): String? {
        return when (category) {
            POICategory.RESTAURANT -> "restaurants"
            POICategory.CAFE -> "cafes"
            POICategory.MUSEUM -> "museums"
            POICategory.PARK -> "parks"
            POICategory.BEACH -> "beaches"
            POICategory.HOTEL -> "hotels"
            POICategory.SHOPPING -> "shopping"
            else -> null
        }
    }

    private fun mapCategoryToGooglePlaces(category: POICategory?): String? {
        return when (category) {
            POICategory.RESTAURANT -> "restaurant"
            POICategory.CAFE -> "cafe"
            POICategory.MUSEUM -> "museum"
            POICategory.ART_GALLERY -> "art_gallery"
            POICategory.PARK -> "park"
            POICategory.HISTORIC -> "historical_landmark"
            POICategory.VIEWPOINT -> "scenic_viewpoint"
            POICategory.BEACH -> "natural_feature"
            POICategory.LAKE -> "natural_feature"
            POICategory.WATERFALL -> "natural_feature"
            POICategory.HIKING -> "hiking_trail"
            POICategory.HOTEL -> "lodging"
            POICategory.LAUNDROMAT -> "laundry"
            POICategory.SHOPPING -> "shopping_mall"
            POICategory.ENTERTAINMENT -> "entertainment_venue"
            POICategory.LANDMARK -> "landmark"
            POICategory.ZOO -> "zoo"
            POICategory.AQUARIUM -> "aquarium"
            POICategory.THEME_PARK -> "amusement_park"
            POICategory.GOVERNMENT -> "government_office"
            POICategory.ATTRACTION -> "tourist_attraction"
            POICategory.EV_CHARGER -> "electric_vehicle_charging_station"
            else -> "point_of_interest"
        }
    }

    private fun mapYelpToCategory(categories: List<com.airoadtrip.data.api.dto.YelpCategory>?): POICategory {
        val aliases = categories?.map { it.alias } ?: emptyList()
        return when {
            aliases.any { it.contains("restaurant") } -> POICategory.RESTAURANT
            aliases.any { it.contains("cafe") || it.contains("coffee") } -> POICategory.CAFE
            aliases.any { it.contains("museum") } -> POICategory.MUSEUM
            aliases.any { it.contains("park") } -> POICategory.PARK
            aliases.any { it.contains("beach") } -> POICategory.BEACH
            aliases.any { it.contains("hotel") || it.contains("lodging") } -> POICategory.HOTEL
            else -> POICategory.ATTRACTION
        }
    }

    private fun mapGooglePlacesToCategory(types: List<String>?): POICategory {
        return when {
            types == null -> POICategory.ATTRACTION
            // More specific categories first
            types.contains("laundry") -> POICategory.LAUNDROMAT
            types.contains("zoo") -> POICategory.ZOO
            types.contains("aquarium") -> POICategory.AQUARIUM
            types.contains("amusement_park") || types.contains("theme_park") -> POICategory.THEME_PARK
            types.contains("art_gallery") -> POICategory.ART_GALLERY
            types.contains("government_office") || types.contains("city_hall") || types.contains("courthouse") -> POICategory.GOVERNMENT
            types.contains("landmark") -> POICategory.LANDMARK
            // Then existing mappings
            types.contains("park") -> POICategory.PARK
            types.contains("restaurant") -> POICategory.RESTAURANT
            types.contains("cafe") -> POICategory.CAFE
            types.contains("museum") -> POICategory.MUSEUM
            types.contains("historical_landmark") || types.contains("landmark") -> POICategory.HISTORIC
            types.contains("scenic_viewpoint") || types.contains("viewpoint") -> POICategory.VIEWPOINT
            types.contains("natural_feature") -> POICategory.BEACH
            types.contains("beach") -> POICategory.BEACH
            types.contains("lake") -> POICategory.LAKE
            types.contains("waterfall") -> POICategory.WATERFALL
            types.contains("hiking_trail") || types.contains("trail") -> POICategory.HIKING
            types.contains("lodging") -> POICategory.HOTEL
            types.contains("hotel") -> POICategory.HOTEL
            types.contains("shopping_mall") -> POICategory.SHOPPING
            types.contains("store") -> POICategory.SHOPPING
            types.contains("entertainment_venue") || types.contains("theater") || types.contains("cinema") -> POICategory.ENTERTAINMENT
            types.contains("electric_vehicle_charging_station") -> POICategory.EV_CHARGER
            types.contains("tourist_attraction") -> POICategory.ATTRACTION
            types.contains("point_of_interest") -> POICategory.ATTRACTION
            else -> POICategory.ATTRACTION
        }
    }

    /**
     * Categorizes Wikipedia pages based on title and content.
     */
    private fun categorizeWikipediaPage(title: String, extract: String?): POICategory {
        val text = "$title ${extract ?: ""}".lowercase()

        return when {
            // Government buildings
            text.contains("city hall") ||
            text.contains("courthouse") ||
            text.contains("government") ||
            text.contains("capitol") -> POICategory.GOVERNMENT

            // Zoos and aquariums
            text.contains("zoo") ||
            text.contains("wildlife park") -> POICategory.ZOO

            text.contains("aquarium") ||
            text.contains("marine") -> POICategory.AQUARIUM

            // Theme parks
            text.contains("theme park") ||
            text.contains("amusement park") ||
            text.contains("water park") -> POICategory.THEME_PARK

            // Art galleries
            text.contains("art gallery") ||
            text.contains("gallery of art") -> POICategory.ART_GALLERY

            // Laundromats
            text.contains("laundromat") ||
            text.contains("laundry") ||
            text.contains("wash and fold") -> POICategory.LAUNDROMAT

            // Parks and natural features
            text.contains("park") ||
            text.contains("garden") ||
            text.contains("trail") ||
            text.contains("forest") ||
            text.contains("wildlife") -> POICategory.PARK

            // Beaches and water features
            text.contains("beach") ||
            text.contains("lake") ||
            text.contains("river") ||
            text.contains("waterfront") -> POICategory.BEACH

            // Museums and cultural sites
            text.contains("museum") ||
            text.contains("gallery") -> POICategory.MUSEUM

            // Historic landmarks
            text.contains("historic") ||
            text.contains("monument") ||
            text.contains("memorial") -> POICategory.HISTORIC

            // Landmarks (statues, towers, etc.)
            text.contains("statue") ||
            text.contains("tower") ||
            text.contains("bridge") ||
            text.contains("landmark") -> POICategory.LANDMARK

            // Hotels and lodging
            text.contains("hotel") ||
            text.contains("resort") ||
            text.contains("inn") ||
            text.contains("lodge") -> POICategory.HOTEL

            // Restaurants and dining
            text.contains("restaurant") ||
            text.contains("diner") ||
            text.contains("eatery") -> POICategory.RESTAURANT

            // Cafes
            text.contains("cafe") ||
            text.contains("coffee") ||
            text.contains("bakery") -> POICategory.CAFE

            // Shopping
            text.contains("mall") ||
            text.contains("market") ||
            text.contains("shopping") -> POICategory.SHOPPING

            // Default to landmark for Wikipedia entries (typically notable places)
            else -> POICategory.LANDMARK
        }
    }

    companion object {
        private const val TAG = "POIRepository"
        private const val DEFAULT_RADIUS = 5000 // meters (~3 miles)
        private val GOOGLE_PLACES_API_KEY = BuildConfig.GOOGLE_PLACES_API_KEY

        /** Google Places content may be cached for at most 30 days. */
        private val SEARCH_CACHE_TTL_MILLIS = java.util.concurrent.TimeUnit.DAYS.toMillis(30)
        private const val ID_SEPARATOR = "\n"
        private const val WIKIPEDIA_SEARCH = "WIKIPEDIA"

        /** Categories searched when none are selected (each is one paid Places request). */
        private val DEFAULT_CATEGORIES = listOf(
            POICategory.LANDMARK,
            POICategory.MUSEUM,
            POICategory.PARK,
            POICategory.RESTAURANT,
            POICategory.HISTORIC,
            POICategory.VIEWPOINT
        )
    }
}
