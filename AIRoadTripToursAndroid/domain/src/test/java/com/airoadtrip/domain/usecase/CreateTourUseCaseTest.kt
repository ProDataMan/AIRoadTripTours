package com.airoadtrip.domain.usecase

import com.airoadtrip.core.models.Tour
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.repository.TourRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CreateTourUseCaseTest {

    private val repository = mockk<TourRepository>()
    private val useCase = CreateTourUseCase(repository)
    private val pois = listOf(testPOI("1"), testPOI("2"))

    @Test
    fun `passes the name, stops and interests to the repository`() = runTest {
        val tour = Tour(id = "t1", name = "Coast", pois = pois)
        coEvery { repository.createTour(any(), any(), any()) } returns Result.success(tour)

        val result = useCase("Coast", pois, listOf("history"))

        assertEquals(tour, result.getOrNull())
        coVerify(exactly = 1) { repository.createTour("Coast", pois, listOf("history")) }
    }

    @Test
    fun `returns the repository's error`() = runTest {
        val error = IllegalArgumentException("No stops")
        coEvery { repository.createTour(any(), any(), any()) } returns Result.error(error)

        val result = useCase("Empty", emptyList(), emptyList())

        assertTrue(result.isError)
        assertSame(error, result.exceptionOrNull())
    }
}
