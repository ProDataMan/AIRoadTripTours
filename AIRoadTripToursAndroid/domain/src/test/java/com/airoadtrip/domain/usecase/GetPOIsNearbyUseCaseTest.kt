package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.data.repository.POIRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for GetPOIsNearbyUseCase.
 */
class GetPOIsNearbyUseCaseTest {

    private lateinit var mockRepository: POIRepository
    private lateinit var useCase: GetPOIsNearbyUseCase

    @Before
    fun setup() {
        mockRepository = mockk()
        useCase = GetPOIsNearbyUseCase(mockRepository)
    }

    @Test
    fun `invoke returns POIs from repository`() = runTest {
        val location = Location(latitude = 37.7749, longitude = -122.4194)
        val expectedPOIs = createTestPOIs(5)

        coEvery {
            mockRepository.getPOIsNearLocation(
                latitude = location.latitude,
                longitude = location.longitude,
                radiusInMiles = any()
            )
        } returns expectedPOIs

        val result = useCase(location)

        assertTrue("Result should be success", result.isSuccess)
        assertEquals("Should return POIs", expectedPOIs.size, result.getOrNull()?.size)
        coVerify {
            mockRepository.getPOIsNearLocation(
                latitude = location.latitude,
                longitude = location.longitude,
                radiusInMiles = any()
            )
        }
    }

    @Test
    fun `invoke filters POIs by interests when provided`() = runTest {
        val location = Location(latitude = 37.7749, longitude = -122.4194)
        val allPOIs = listOf(
            createTestPOI(id = "1", category = "museum", latitude = 37.775, longitude = -122.420),
            createTestPOI(id = "2", category = "park", latitude = 37.776, longitude = -122.421),
            createTestPOI(id = "3", category = "museum", latitude = 37.777, longitude = -122.422),
            createTestPOI(id = "4", category = "restaurant", latitude = 37.778, longitude = -122.423)
        )

        coEvery {
            mockRepository.getPOIsNearLocation(any(), any(), any())
        } returns allPOIs

        val result = useCase(
            location = location,
            interests = listOf("museum")
        )

        val pois = result.getOrNull()
        assertNotNull("Result should not be null", pois)
        assertEquals("Should only return museums", 2, pois?.size)
        assertTrue("All POIs should be museums", pois?.all { it.category == "museum" } == true)
    }

    @Test
    fun `invoke sorts POIs by distance from location`() = runTest {
        val location = Location(latitude = 37.7749, longitude = -122.4194)
        val pois = listOf(
            createTestPOI(id = "far", latitude = 37.800, longitude = -122.450),   // Farther
            createTestPOI(id = "near", latitude = 37.776, longitude = -122.420),  // Closer
            createTestPOI(id = "mid", latitude = 37.790, longitude = -122.435)    // Middle
        )

        coEvery {
            mockRepository.getPOIsNearLocation(any(), any(), any())
        } returns pois

        val result = useCase(location)

        val sortedPOIs = result.getOrNull()
        assertNotNull("Result should not be null", sortedPOIs)
        assertEquals("First POI should be nearest", "near", sortedPOIs?.get(0)?.id)
        assertEquals("Last POI should be farthest", "far", sortedPOIs?.get(2)?.id)
    }

    @Test
    fun `invoke limits results to specified count`() = runTest {
        val location = Location(latitude = 37.7749, longitude = -122.4194)
        val manyPOIs = createTestPOIs(50)

        coEvery {
            mockRepository.getPOIsNearLocation(any(), any(), any())
        } returns manyPOIs

        val result = useCase(
            location = location,
            limit = 10
        )

        val pois = result.getOrNull()
        assertNotNull("Result should not be null", pois)
        assertEquals("Should limit to 10 POIs", 10, pois?.size)
    }

    @Test
    fun `invoke returns failure when repository throws exception`() = runTest {
        val location = Location(latitude = 37.7749, longitude = -122.4194)

        coEvery {
            mockRepository.getPOIsNearLocation(any(), any(), any())
        } throws RuntimeException("Network error")

        val result = useCase(location)

        assertTrue("Result should be failure", result.isFailure)
        assertTrue("Should be UseCaseException", result.exceptionOrNull() is UseCaseException.FetchError)
    }

    @Test
    fun `invoke uses custom radius when provided`() = runTest {
        val location = Location(latitude = 37.7749, longitude = -122.4194)
        val customRadius = 25.0
        val expectedPOIs = createTestPOIs(3)

        coEvery {
            mockRepository.getPOIsNearLocation(
                latitude = any(),
                longitude = any(),
                radiusInMiles = customRadius
            )
        } returns expectedPOIs

        useCase(
            location = location,
            radiusMiles = customRadius
        )

        coVerify {
            mockRepository.getPOIsNearLocation(
                latitude = location.latitude,
                longitude = location.longitude,
                radiusInMiles = customRadius
            )
        }
    }

    // Helper Functions

    private fun createTestPOIs(count: Int): List<POI> {
        return (1..count).map { index ->
            createTestPOI(
                id = "poi_$index",
                latitude = 37.7749 + (index * 0.01),
                longitude = -122.4194 + (index * 0.01)
            )
        }
    }

    private fun createTestPOI(
        id: String = "test_poi",
        category: String = "attraction",
        latitude: Double = 37.7749,
        longitude: Double = -122.4194
    ): POI {
        return POI(
            id = id,
            name = "Test POI $id",
            description = "Test description",
            location = Location(latitude = latitude, longitude = longitude),
            category = category,
            rating = null,
            photoUrl = null,
            source = "test",
            wikiExtract = null
        )
    }
}
