package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for CreateTourUseCase.
 */
class CreateTourUseCaseTest {

    private lateinit var useCase: CreateTourUseCase

    @Before
    fun setup() {
        useCase = CreateTourUseCase()
    }

    @Test
    fun `invoke creates tour with valid POIs`() = runTest {
        val startLocation = Location(latitude = 37.7749, longitude = -122.4194)
        val pois = createTestPOIs(3)

        val result = useCase(
            pois = pois,
            startLocation = startLocation,
            tourName = "Test Tour"
        )

        assertTrue("Result should be success", result.isSuccess)
        val tourResult = result.getOrNull()
        assertNotNull("Tour result should not be null", tourResult)
        assertEquals("Should have 3 sessions", 3, tourResult?.sessions?.size)
        assertEquals("Tour name should match", "Test Tour", tourResult?.tourName)
    }

    @Test
    fun `invoke returns failure when POI list is empty`() = runTest {
        val startLocation = Location(latitude = 37.7749, longitude = -122.4194)
        val emptyPOIs = emptyList<POI>()

        val result = useCase(
            pois = emptyPOIs,
            startLocation = startLocation
        )

        assertTrue("Result should be failure", result.isFailure)
        assertTrue("Should be ValidationError", result.exceptionOrNull() is UseCaseException.ValidationError)
    }

    @Test
    fun `invoke optimizes route using nearest neighbor`() = runTest {
        val startLocation = Location(latitude = 37.7749, longitude = -122.4194) // San Francisco
        val pois = listOf(
            createTestPOI(id = "far", latitude = 37.900, longitude = -122.500),   // Farthest
            createTestPOI(id = "near", latitude = 37.780, longitude = -122.420),  // Nearest
            createTestPOI(id = "mid", latitude = 37.850, longitude = -122.450)    // Middle
        )

        val result = useCase(
            pois = pois,
            startLocation = startLocation
        )

        val sessions = result.getOrNull()?.sessions
        assertNotNull("Sessions should not be null", sessions)

        // First POI should be nearest to start location
        assertEquals("First POI should be nearest", "near", sessions?.get(0)?.poi?.id)
    }

    @Test
    fun `invoke calculates total distance correctly`() = runTest {
        val startLocation = Location(latitude = 37.7749, longitude = -122.4194)
        val pois = listOf(
            createTestPOI(latitude = 37.780, longitude = -122.420),
            createTestPOI(latitude = 37.790, longitude = -122.430)
        )

        val result = useCase(
            pois = pois,
            startLocation = startLocation
        )

        val tourResult = result.getOrNull()
        assertNotNull("Tour result should not be null", tourResult)
        assertTrue("Total distance should be greater than 0", tourResult!!.totalDistanceMiles > 0)
    }

    @Test
    fun `invoke estimates duration based on distance`() = runTest {
        val startLocation = Location(latitude = 37.7749, longitude = -122.4194)
        val pois = createTestPOIs(3)

        val result = useCase(
            pois = pois,
            startLocation = startLocation
        )

        val tourResult = result.getOrNull()
        assertNotNull("Tour result should not be null", tourResult)
        assertTrue("Duration should be greater than 0", tourResult!!.estimatedDurationMinutes > 0)
    }

    @Test
    fun `invoke creates sessions without narrations`() = runTest {
        val startLocation = Location(latitude = 37.7749, longitude = -122.4194)
        val pois = createTestPOIs(2)

        val result = useCase(
            pois = pois,
            startLocation = startLocation
        )

        val sessions = result.getOrNull()?.sessions
        assertNotNull("Sessions should not be null", sessions)
        assertTrue("Sessions should not have narrations", sessions?.all { it.narration == null } == true)
    }

    @Test
    fun `formattedDistance returns human-readable string`() {
        val tourResult = TourResult(
            sessions = emptyList(),
            totalDistanceMiles = 45.7,
            estimatedDurationMinutes = 90,
            tourName = "Test"
        )

        assertEquals("Distance format incorrect", "45.7 miles", tourResult.formattedDistance())
    }

    @Test
    fun `formattedDuration returns hours and minutes when over 60 minutes`() {
        val tourResult = TourResult(
            sessions = emptyList(),
            totalDistanceMiles = 100.0,
            estimatedDurationMinutes = 125,
            tourName = "Test"
        )

        assertEquals("Duration format incorrect", "2h 5m", tourResult.formattedDuration())
    }

    @Test
    fun `formattedDuration returns minutes only when under 60 minutes`() {
        val tourResult = TourResult(
            sessions = emptyList(),
            totalDistanceMiles = 30.0,
            estimatedDurationMinutes = 45,
            tourName = "Test"
        )

        assertEquals("Duration format incorrect", "45m", tourResult.formattedDuration())
    }

    @Test
    fun `invoke handles single POI correctly`() = runTest {
        val startLocation = Location(latitude = 37.7749, longitude = -122.4194)
        val singlePOI = listOf(createTestPOI())

        val result = useCase(
            pois = singlePOI,
            startLocation = startLocation
        )

        assertTrue("Result should be success", result.isSuccess)
        val tourResult = result.getOrNull()
        assertEquals("Should have 1 session", 1, tourResult?.sessions?.size)
        assertTrue("Distance should be greater than 0", tourResult!!.totalDistanceMiles > 0)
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
        latitude: Double = 37.7749,
        longitude: Double = -122.4194
    ): POI {
        return POI(
            id = id,
            name = "Test POI $id",
            description = "Test description",
            location = Location(latitude = latitude, longitude = longitude),
            category = "attraction",
            rating = null,
            photoUrl = null,
            source = "test",
            wikiExtract = null
        )
    }
}
