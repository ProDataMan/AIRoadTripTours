package com.airoadtrip.domain.usecase

import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.repository.AIContext
import com.airoadtrip.domain.repository.AIService
import com.airoadtrip.domain.repository.AIStyle
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class GenerateNarrationUseCaseTest {

    private val aiService = mockk<AIService>()
    private val useCase = GenerateNarrationUseCase(aiService)
    private val poi = testPOI()

    @Test
    fun `uses an educational style and no extra context by default`() = runTest {
        coEvery { aiService.generatePOINarration(any(), any(), any()) } returns Result.success("A story")

        assertEquals("A story", useCase(poi).getOrNull())

        coVerify(exactly = 1) {
            aiService.generatePOINarration(poi, AIContext(emptyList(), null, null), AIStyle.EDUCATIONAL)
        }
    }

    @Test
    fun `passes previous stops, interests, distance and style`() = runTest {
        coEvery { aiService.generatePOINarration(any(), any(), any()) } returns Result.success("A story")
        val previous = listOf(testPOI("earlier"))

        useCase(poi, previous, listOf("architecture"), 2.5, AIStyle.BRIEF)

        coVerify(exactly = 1) {
            aiService.generatePOINarration(poi, AIContext(previous, listOf("architecture"), 2.5), AIStyle.BRIEF)
        }
    }

    @Test
    fun `returns the service's error`() = runTest {
        val error = RuntimeException("Network error")
        coEvery { aiService.generatePOINarration(any(), any(), any()) } returns Result.error(error)

        assertSame(error, useCase(poi).exceptionOrNull())
    }
}
