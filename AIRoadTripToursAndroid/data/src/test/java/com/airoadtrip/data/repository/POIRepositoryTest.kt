package com.airoadtrip.data.repository

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.core.utils.Result
import com.airoadtrip.data.api.*
import com.airoadtrip.data.api.dto.*
import com.airoadtrip.data.cache.MemoryCache
import com.airoadtrip.data.db.dao.ApiResponseCacheDao
import com.airoadtrip.data.db.dao.POIDao
import com.airoadtrip.data.db.entity.POIEntity
import com.airoadtrip.domain.repository.CacheStrategy
import com.airoadtrip.domain.service.UsageTracker
import io.mockk.*
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for POIRepository.
 */
class POIRepositoryTest {

    private lateinit var repository: POIRepositoryImpl
    private lateinit var wikipediaApi: WikipediaApi
    private lateinit var yelpApi: YelpApi
    private lateinit var newsApi: NewsApi
    private lateinit var placesApi: GooglePlacesApi
    private lateinit var poiDao: POIDao
    private lateinit var memoryCache: MemoryCache
    private lateinit var enrichPOIDescriptionUseCase: com.airoadtrip.domain.usecase.EnrichPOIDescriptionUseCase
    private lateinit var responseCacheDao: ApiResponseCacheDao
    private lateinit var usageTracker: UsageTracker
    private lateinit var fetchWikipediaCommonsImagesUseCase: com.airoadtrip.data.usecase.FetchWikipediaCommonsImagesUseCase

    private val testLocation = Location(latitude = 37.7749, longitude = -122.4194)
    private val testPOI = POI(
        id = "test_poi_1",
        name = "Golden Gate Bridge",
        category = POICategory.ATTRACTION,
        location = testLocation,
        description = "Iconic suspension bridge",
        tags = listOf("landmark", "bridge"),
        distance = 1.5
    )

    @Before
    fun setup() {
        wikipediaApi = mockk()
        yelpApi = mockk()
        newsApi = mockk()
        placesApi = mockk()
        poiDao = mockk()
        memoryCache = mockk(relaxed = true)
        enrichPOIDescriptionUseCase = mockk()
        coEvery { enrichPOIDescriptionUseCase(any()) } answers { firstArg() }
        responseCacheDao = mockk(relaxed = true)
        coEvery { responseCacheDao.get(any(), any()) } returns null
        usageTracker = mockk(relaxed = true)
        fetchWikipediaCommonsImagesUseCase = mockk(relaxed = true)

        repository = POIRepositoryImpl(
            wikipediaApi = wikipediaApi,
            yelpApi = yelpApi,
            newsApi = newsApi,
            placesApi = placesApi,
            poiDao = poiDao,
            memoryCache = memoryCache,
            enrichPOIDescriptionUseCase = enrichPOIDescriptionUseCase,
            fetchWikipediaCommonsImagesUseCase = fetchWikipediaCommonsImagesUseCase,
            responseCacheDao = responseCacheDao,
            usageTracker = usageTracker
        )
    }

    @After
    fun teardown() {
        clearAllMocks()
    }

    @Test
    fun `getPOIsNear returns cached data when using CacheFirst strategy and cache hit`() = runTest {
        // Arrange: every per-category search is already in the memory cache
        every { memoryCache.get<List<POI>>(any()) } returns listOf(testPOI)

        // Act
        val result = repository.getPOIsNear(
            location = testLocation,
            radius = 5000,
            categories = null,
            strategy = CacheStrategy.CacheFirst
        )

        // Assert: served from cache, nothing paid for, cache hits recorded as savings
        assertTrue(result is Result.Success)
        val pois = (result as Result.Success<List<POI>>).data
        assertEquals(listOf(testPOI.id), pois.map { it.id })
        coVerify(exactly = 0) { placesApi.searchNearby(any(), any(), any(), any()) }
        coVerify(exactly = 0) { wikipediaApi.searchNearby(coordinates = any(), radius = any(), limit = any()) }
        verify(atLeast = 1) { usageTracker.record(match { it.cacheHit && it.savedUsd > 0 }) }
    }

    @Test
    fun `getPOIsNear fetches from network when cache miss`() = runTest {
        // Arrange
        every { memoryCache.get<List<POI>>(any()) } returns null
        coEvery { poiDao.getById(any()) } returns null

        val wikiResponse = WikipediaSearchResponse(
            query = WikipediaQuery(
                geosearch = listOf(
                    WikipediaGeoResult(
                        pageId = 123,
                        title = "Golden Gate Bridge",
                        lat = 37.7749,
                        lon = -122.4194,
                        distance = 100.0
                    )
                )
            )
        )

        val wikiPageResponse = WikipediaPageResponse(
            query = WikipediaQuery(
                pages = mapOf(
                    "123" to WikipediaPage(
                        pageId = 123,
                        title = "Golden Gate Bridge",
                        extract = "Iconic suspension bridge",
                        thumbnail = WikipediaThumbnail(
                            source = "https://example.com/image.jpg",
                            width = 500,
                            height = 300
                        )
                    )
                )
            )
        )

        coEvery {
            wikipediaApi.searchNearby(
                coordinates = any(),
                radius = any(),
                limit = any()
            )
        } returns wikiResponse
        coEvery { wikipediaApi.getPages(pageIds = any()) } returns wikiPageResponse
        coEvery { placesApi.searchNearby(any(), any(), any(), any()) } returns GooglePlacesSearchResponse(
            results = emptyList(),
            status = "ZERO_RESULTS"
        )
        coEvery { poiDao.insertAll(any()) } just Runs

        // Act
        val result = repository.getPOIsNear(
            location = testLocation,
            radius = 5000,
            categories = null,
            strategy = CacheStrategy.CacheFirst
        )

        // Assert: results fetched, then cached per search (including empty results)
        assertTrue(result is Result.Success)
        val pois = (result as Result.Success<List<POI>>).data
        assertTrue(pois.isNotEmpty())
        assertEquals("Golden Gate Bridge", pois.first().name)

        coVerify { wikipediaApi.searchNearby(coordinates = any(), radius = any(), limit = any()) }
        coVerify { poiDao.insertAll(any()) }
        coVerify(atLeast = 1) { responseCacheDao.put(any()) }
    }

    @Test
    fun `getPOIById returns from memory cache when available`() = runTest {
        // Arrange
        val cacheKey = "poi:test_poi_1"
        every { memoryCache.get<POI>(cacheKey) } returns testPOI

        // Act
        val result = repository.getPOIById("test_poi_1")

        // Assert
        assertTrue(result is Result.Success)
        assertEquals(testPOI, (result as Result.Success<POI>).data)
        verify(exactly = 1) { memoryCache.get<POI>(cacheKey) }
        coVerify(exactly = 0) { poiDao.getById(any()) }
    }

    @Test
    fun `getPOIById returns from disk when not in memory cache`() = runTest {
        // Arrange
        val cacheKey = "poi:test_poi_1"
        val entity = POIEntity.fromDomain(testPOI)

        every { memoryCache.get<POI>(cacheKey) } returns null
        coEvery { poiDao.getById("test_poi_1") } returns entity

        // Act
        val result = repository.getPOIById("test_poi_1")

        // Assert
        assertTrue(result is Result.Success)
        assertEquals(testPOI.name, (result as Result.Success<POI>).data.name)
        verify { memoryCache.put(cacheKey, any()) }
        coVerify { poiDao.getById("test_poi_1") }
    }

    @Test
    fun `getPOIById returns error when not found`() = runTest {
        // Arrange
        val cacheKey = "poi:unknown_poi"
        every { memoryCache.get<POI>(cacheKey) } returns null
        coEvery { poiDao.getById("unknown_poi") } returns null

        // Act
        val result = repository.getPOIById("unknown_poi")

        // Assert
        assertTrue(result is Result.Error)
        assertEquals("POI not found: unknown_poi", result.exceptionOrNull()?.message)
    }

    @Test
    fun `getPOIsNear with NetworkOnly strategy always fetches from network`() = runTest {
        // Arrange
        val wikiResponse = WikipediaSearchResponse(
            query = WikipediaQuery(
                geosearch = listOf(
                    WikipediaGeoResult(123, "Test Place", 37.7749, -122.4194, 100.0)
                )
            )
        )

        val wikiPageResponse = WikipediaPageResponse(
            query = WikipediaQuery(
                pages = mapOf(
                    "123" to WikipediaPage(123, "Test Place", "Description")
                )
            )
        )

        coEvery {
            wikipediaApi.searchNearby(
                coordinates = any(),
                radius = any(),
                limit = any()
            )
        } returns wikiResponse
        coEvery { wikipediaApi.getPages(pageIds = any()) } returns wikiPageResponse
        coEvery { placesApi.searchNearby(any(), any(), any(), any()) } returns GooglePlacesSearchResponse(
            results = emptyList(),
            status = "ZERO_RESULTS"
        )
        coEvery { poiDao.insertAll(any()) } just Runs
        coEvery { poiDao.getById(any()) } returns null

        // Act
        val result = repository.getPOIsNear(
            location = testLocation,
            radius = 5000,
            categories = null,
            strategy = CacheStrategy.NetworkOnly
        )

        // Assert
        assertTrue(result is Result.Success)
        verify(exactly = 0) { memoryCache.get<List<POI>>(any()) }
        coVerify { wikipediaApi.searchNearby(coordinates = any(), radius = any(), limit = any()) }
    }
}

