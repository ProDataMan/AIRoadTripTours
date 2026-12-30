package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.repository.CacheStrategy
import com.airoadtrip.domain.repository.POIRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class GetPOIsNearbyUseCaseTest {

    private val repository = mockk<POIRepository>()
    private val useCase = GetPOIsNearbyUseCase(repository)
    private val location = Location(latitude = 37.7749, longitude = -122.4194)

    @Test
    fun `searches 5 km around, cache first, by default`() = runTest {
        val pois = listOf(testPOI("1"), testPOI("2"))
        coEvery { repository.getPOIsNear(any(), any(), any(), any()) } returns Result.success(pois)

        assertEquals(pois, useCase(location).getOrNull())

        // Cache first matters: every network search is a paid Places call.
        coVerify(exactly = 1) { repository.getPOIsNear(location, 5000, null, CacheStrategy.CacheFirst) }
    }

    @Test
    fun `passes radius, categories and strategy`() = runTest {
        coEvery { repository.getPOIsNear(any(), any(), any(), any()) } returns Result.success(emptyList())
        val categories = setOf(POICategory.MUSEUM)

        useCase(location, 40234, categories, CacheStrategy.CacheOnly)

        coVerify(exactly = 1) { repository.getPOIsNear(location, 40234, categories, CacheStrategy.CacheOnly) }
    }

    @Test
    fun `returns the repository's error`() = runTest {
        val error = RuntimeException("Network error")
        coEvery { repository.getPOIsNear(any(), any(), any(), any()) } returns Result.error(error)

        assertSame(error, useCase(location).exceptionOrNull())
    }
}
