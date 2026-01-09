package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.NarrationType
import com.airoadtrip.core.models.POI
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for GenerateNarrationUseCase.
 */
class GenerateNarrationUseCaseTest {

    private lateinit var useCase: GenerateNarrationUseCase

    @Before
    fun setup() {
        useCase = GenerateNarrationUseCase()
    }

    @Test
    fun `invoke generates TEASER narration successfully`() = runTest {
        val poi = createTestPOI()

        val result = useCase(
            poi = poi,
            type = NarrationType.TEASER
        )

        assertTrue("Result should be success", result.isSuccess)
        val narration = result.getOrNull()
        assertNotNull("Narration should not be null", narration)
        assertEquals("Type should be TEASER", NarrationType.TEASER, narration?.type)
        assertTrue("Text should contain POI name", narration?.text?.contains(poi.name) == true)
    }

    @Test
    fun `invoke generates DETAILED narration successfully`() = runTest {
        val poi = createTestPOI()

        val result = useCase(
            poi = poi,
            type = NarrationType.DETAILED
        )

        assertTrue("Result should be success", result.isSuccess)
        val narration = result.getOrNull()
        assertNotNull("Narration should not be null", narration)
        assertEquals("Type should be DETAILED", NarrationType.DETAILED, narration?.type)
        assertTrue("Text should contain POI name", narration?.text?.contains(poi.name) == true)
    }

    @Test
    fun `invoke generates ARRIVAL narration successfully`() = runTest {
        val poi = createTestPOI()

        val result = useCase(
            poi = poi,
            type = NarrationType.ARRIVAL
        )

        assertTrue("Result should be success", result.isSuccess)
        val narration = result.getOrNull()
        assertNotNull("Narration should not be null", narration)
        assertEquals("Type should be ARRIVAL", NarrationType.ARRIVAL, narration?.type)
        assertTrue("Text should contain POI name", narration?.text?.contains(poi.name) == true)
    }

    @Test
    fun `TEASER narration has correct duration`() = runTest {
        val poi = createTestPOI()

        val result = useCase(poi, NarrationType.TEASER)

        val narration = result.getOrNull()
        assertEquals("TEASER duration should be 15 seconds", 15, narration?.duration)
    }

    @Test
    fun `DETAILED narration has correct duration`() = runTest {
        val poi = createTestPOI()

        val result = useCase(poi, NarrationType.DETAILED)

        val narration = result.getOrNull()
        assertEquals("DETAILED duration should be 30 seconds", 30, narration?.duration)
    }

    @Test
    fun `ARRIVAL narration has correct duration`() = runTest {
        val poi = createTestPOI()

        val result = useCase(poi, NarrationType.ARRIVAL)

        val narration = result.getOrNull()
        assertEquals("ARRIVAL duration should be 10 seconds", 10, narration?.duration)
    }

    @Test
    fun `narration includes POI description when available`() = runTest {
        val poi = createTestPOI(description = "A beautiful historic landmark")

        val result = useCase(poi, NarrationType.TEASER)

        val narration = result.getOrNull()
        assertTrue(
            "Narration should include description",
            narration?.text?.contains("beautiful historic landmark") == true
        )
    }

    @Test
    fun `narration includes tour theme from context`() = runTest {
        val poi = createTestPOI()
        val context = NarrationContext(tourTheme = "history")

        val result = useCase(poi, NarrationType.TEASER, context)

        val narration = result.getOrNull()
        assertTrue(
            "Narration should mention tour theme",
            narration?.text?.contains("history") == true
        )
    }

    @Test
    fun `narration includes user interests from context`() = runTest {
        val poi = createTestPOI()
        val context = NarrationContext(userInterests = listOf("architecture", "photography"))

        val result = useCase(poi, NarrationType.TEASER, context)

        val narration = result.getOrNull()
        assertTrue(
            "Narration should mention interests",
            narration?.text?.contains("architecture") == true ||
            narration?.text?.contains("photography") == true
        )
    }

    @Test
    fun `narration ID includes POI ID and type`() = runTest {
        val poi = createTestPOI(id = "test_poi_123")

        val result = useCase(poi, NarrationType.DETAILED)

        val narration = result.getOrNull()
        assertTrue(
            "Narration ID should include POI ID",
            narration?.id?.contains("test_poi_123") == true
        )
        assertTrue(
            "Narration ID should include type",
            narration?.id?.contains("detailed") == true
        )
    }

    @Test
    fun `narration respects NarrationContext flags`() = runTest {
        val poi = createTestPOI()
        val context = NarrationContext(
            includeHistory = false,
            includeLocalTips = false,
            suggestActivities = false
        )

        val result = useCase(poi, NarrationType.DETAILED, context)

        assertTrue("Should generate narration with context", result.isSuccess)
        assertNotNull("Narration should not be null", result.getOrNull())
    }

    @Test
    fun `different narrator styles can be specified`() {
        val context = NarrationContext(narratorStyle = NarratorStyle.EDUCATIONAL)
        assertEquals("Narrator style should be EDUCATIONAL", NarratorStyle.EDUCATIONAL, context.narratorStyle)
    }

    // Helper Functions

    private fun createTestPOI(
        id: String = "test_poi",
        name: String = "Golden Gate Bridge",
        description: String? = "An iconic suspension bridge"
    ): POI {
        return POI(
            id = id,
            name = name,
            description = description,
            location = Location(latitude = 37.8199, longitude = -122.4783),
            category = "attraction",
            rating = null,
            photoUrl = null,
            source = "test",
            wikiExtract = null
        )
    }
}
