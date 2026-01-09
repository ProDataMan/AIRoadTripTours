package com.airoadtrip.domain.monitor

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for ProximityMonitor.
 *
 * Tests proximity calculations and narration phase triggers.
 */
class ProximityMonitorTest {

    private lateinit var proximityMonitor: ProximityMonitor

    @Before
    fun setup() {
        proximityMonitor = ProximityMonitor()
    }

    // ETA Calculation Tests

    @Test
    fun `estimatedTimeToArrival returns correct ETA with known speed`() {
        val currentLocation = Location(latitude = 37.7749, longitude = -122.4194) // San Francisco
        val poi = createTestPOI(latitude = 37.8044, longitude = -122.2712) // Oakland, ~10 miles
        val speed = 60.0 // mph

        val eta = proximityMonitor.estimatedTimeToArrival(currentLocation, poi, speed)

        // Should be approximately 10 minutes (600 seconds) at 60 mph
        assertTrue("ETA should be around 600 seconds", eta in 550.0..650.0)
    }

    @Test
    fun `estimatedTimeToArrival uses default speed when current speed is null`() {
        val currentLocation = Location(latitude = 37.7749, longitude = -122.4194)
        val poi = createTestPOI(latitude = 37.8044, longitude = -122.2712)

        val eta = proximityMonitor.estimatedTimeToArrival(currentLocation, poi, currentSpeed = null)

        // Should use default speed (45 mph)
        assertTrue("ETA should be calculated with default speed", eta > 0 && eta.isFinite())
    }

    @Test
    fun `estimatedTimeToArrival returns infinity when speed is zero`() {
        val currentLocation = Location(latitude = 37.7749, longitude = -122.4194)
        val poi = createTestPOI(latitude = 37.8044, longitude = -122.2712)
        val speed = 0.0

        val eta = proximityMonitor.estimatedTimeToArrival(currentLocation, poi, speed)

        assertTrue("ETA should be infinity when stationary", eta == Double.POSITIVE_INFINITY)
    }

    // Teaser Trigger Tests

    @Test
    fun `shouldTriggerTeaser returns true when ETA is between 3-5 minutes`() {
        val distanceMiles = 3.5
        val eta = 240.0 // 4 minutes in seconds

        assertTrue(
            "Teaser should trigger at 4 minutes",
            proximityMonitor.shouldTriggerTeaser(distanceMiles, eta)
        )
    }

    @Test
    fun `shouldTriggerTeaser returns false when ETA is less than 3 minutes`() {
        val distanceMiles = 2.0
        val eta = 120.0 // 2 minutes

        assertFalse(
            "Teaser should not trigger at 2 minutes",
            proximityMonitor.shouldTriggerTeaser(distanceMiles, eta)
        )
    }

    @Test
    fun `shouldTriggerTeaser returns false when ETA is more than 5 minutes`() {
        val distanceMiles = 6.0
        val eta = 360.0 // 6 minutes

        assertFalse(
            "Teaser should not trigger at 6 minutes",
            proximityMonitor.shouldTriggerTeaser(distanceMiles, eta)
        )
    }

    @Test
    fun `shouldTriggerTeaser returns false when ETA is infinite`() {
        val distanceMiles = 5.0
        val eta = Double.POSITIVE_INFINITY

        assertFalse(
            "Teaser should not trigger with infinite ETA",
            proximityMonitor.shouldTriggerTeaser(distanceMiles, eta)
        )
    }

    // Detailed Trigger Tests

    @Test
    fun `shouldTriggerDetailed returns true when ETA is between 1-2 minutes`() {
        val distanceMiles = 1.5
        val eta = 90.0 // 1.5 minutes in seconds

        assertTrue(
            "Detailed should trigger at 1.5 minutes",
            proximityMonitor.shouldTriggerDetailed(distanceMiles, eta)
        )
    }

    @Test
    fun `shouldTriggerDetailed returns false when ETA is less than 1 minute`() {
        val distanceMiles = 0.5
        val eta = 30.0 // 30 seconds

        assertFalse(
            "Detailed should not trigger at 30 seconds",
            proximityMonitor.shouldTriggerDetailed(distanceMiles, eta)
        )
    }

    @Test
    fun `shouldTriggerDetailed returns false when ETA is more than 2 minutes`() {
        val distanceMiles = 2.5
        val eta = 150.0 // 2.5 minutes

        assertFalse(
            "Detailed should not trigger at 2.5 minutes",
            proximityMonitor.shouldTriggerDetailed(distanceMiles, eta)
        )
    }

    // Arrival Trigger Tests

    @Test
    fun `shouldTriggerArrival returns true when ETA is less than 1 minute`() {
        val distanceMiles = 0.6
        val eta = 45.0 // 45 seconds

        assertTrue(
            "Arrival should trigger at 45 seconds",
            proximityMonitor.shouldTriggerArrival(distanceMiles, eta)
        )
    }

    @Test
    fun `shouldTriggerArrival returns true when distance is less than 0_5 miles`() {
        val distanceMiles = 0.3
        val eta = 120.0 // 2 minutes (should still trigger due to distance)

        assertTrue(
            "Arrival should trigger when within 0.5 miles",
            proximityMonitor.shouldTriggerArrival(distanceMiles, eta)
        )
    }

    @Test
    fun `shouldTriggerArrival returns false when both ETA and distance are too large`() {
        val distanceMiles = 1.0
        val eta = 120.0 // 2 minutes

        assertFalse(
            "Arrival should not trigger when too far",
            proximityMonitor.shouldTriggerArrival(distanceMiles, eta)
        )
    }

    // hasPassedPOI Tests

    @Test
    fun `hasPassedPOI returns true when distance increases after being close`() {
        val currentDistance = 0.6
        val previousDistance = 0.3

        assertTrue(
            "Should detect POI has been passed",
            proximityMonitor.hasPassedPOI(currentDistance, previousDistance)
        )
    }

    @Test
    fun `hasPassedPOI returns false when distance is decreasing`() {
        val currentDistance = 0.3
        val previousDistance = 0.6

        assertFalse(
            "Should not detect passing when approaching",
            proximityMonitor.hasPassedPOI(currentDistance, previousDistance)
        )
    }

    @Test
    fun `hasPassedPOI returns false when previous distance was too far`() {
        val currentDistance = 1.0
        val previousDistance = 0.8

        assertFalse(
            "Should not detect passing when never close enough",
            proximityMonitor.hasPassedPOI(currentDistance, previousDistance)
        )
    }

    // calculateTriggerDistances Tests

    @Test
    fun `calculateTriggerDistances returns correct distances for given speed`() {
        val speed = 60.0 // mph

        val distances = proximityMonitor.calculateTriggerDistances(speed)

        // At 60 mph:
        // 5 min = 5 miles
        // 2 min = 2 miles
        // 1 min = 1 mile
        assertEquals("Approaching distance incorrect", 5.0, distances[ProximityMonitor.NarrationPhase.APPROACHING], 0.1)
        assertEquals("Detailed distance incorrect", 2.0, distances[ProximityMonitor.NarrationPhase.DETAILED], 0.1)
        assertEquals("Arrival distance incorrect", 1.0, distances[ProximityMonitor.NarrationPhase.ARRIVAL], 0.1)
    }

    @Test
    fun `calculateTriggerDistances uses default speed when speed is zero`() {
        val speed = 0.0

        val distances = proximityMonitor.calculateTriggerDistances(speed)

        // Should use default speed (45 mph):
        // 5 min = 3.75 miles
        // 2 min = 1.5 miles
        // 1 min = 0.75 miles
        assertTrue("Should use default speed", distances[ProximityMonitor.NarrationPhase.APPROACHING]!! > 0)
    }

    // Helper Functions

    private fun createTestPOI(
        latitude: Double,
        longitude: Double,
        name: String = "Test POI"
    ): POI {
        return POI(
            id = "test_poi_${System.currentTimeMillis()}",
            name = name,
            description = "Test description",
            location = Location(latitude = latitude, longitude = longitude),
            category = "Test",
            rating = null,
            photoUrl = null,
            source = "test",
            wikiExtract = null
        )
    }
}
