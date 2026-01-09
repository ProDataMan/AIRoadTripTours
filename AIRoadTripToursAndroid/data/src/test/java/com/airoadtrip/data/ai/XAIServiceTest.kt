package com.airoadtrip.data.ai

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.data.ai.xai.XAIApi
import com.airoadtrip.data.ai.xai.XAIChatRequest
import com.airoadtrip.data.ai.xai.XAIChatResponse
import com.airoadtrip.data.ai.xai.XAIChoice
import com.airoadtrip.data.ai.xai.XAIMessage
import com.airoadtrip.data.ai.xai.XAIService
import com.airoadtrip.data.ai.xai.XAIUsage
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.Assert.*

/**
 * Tests for XAIService to diagnose API issues.
 */
class XAIServiceTest {

    private val mockApi = mockk<XAIApi>()
    private val service = XAIService(mockApi)

    @Test
    fun `test generatePOITeaser with mock successful response`() = runTest {
        // Arrange
        val poi = POI(
            id = "test-poi",
            name = "Lincoln Park",
            location = Location(41.9292, -87.6339),
            category = POICategory.PARK,
            description = "A large urban park with zoo and gardens"
        )

        val mockResponse = XAIChatResponse(
            id = "test-id",
            objectType = "chat.completion",
            created = System.currentTimeMillis() / 1000,
            model = "grok-beta",
            choices = listOf(
                XAIChoice(
                    index = 0,
                    message = XAIMessage(
                        role = "assistant",
                        content = "Discover the incredible story of Lincoln Park - this 1,200 acre urban oasis was actually built on top of a cemetery in the 1860s!"
                    ),
                    finishReason = "stop"
                )
            ),
            usage = XAIUsage(
                promptTokens = 100,
                completionTokens = 50,
                totalTokens = 150
            )
        )

        coEvery { mockApi.createChatCompletion(any()) } returns mockResponse

        // Act
        val result = service.generatePOITeaser(poi, maxLength = 200)

        // Assert
        assertTrue("Result should be success", result.isSuccess)
        result.onSuccess { narration ->
            println("✅ Generated narration: $narration")
            assertTrue("Narration should not be empty", narration.isNotBlank())
            assertTrue("Narration should contain specific content", narration.contains("Lincoln Park"))
        }
    }

    @Test
    fun `test generatePOITeaser handles network error`() = runTest {
        // Arrange
        val poi = POI(
            id = "test-poi",
            name = "Test Park",
            location = Location(0.0, 0.0),
            category = POICategory.PARK,
            description = null
        )

        coEvery { mockApi.createChatCompletion(any()) } throws java.net.UnknownHostException("api.x.ai")

        // Act
        val result = service.generatePOITeaser(poi, maxLength = 200)

        // Assert
        assertTrue("Result should be error", result.isFailure)
        result.onFailure { error ->
            println("❌ Network error: ${error.message}")
            assertTrue("Error should mention network", error.message?.contains("Network error") == true)
            assertTrue("Error should mention xAI API", error.message?.contains("xAI API") == true)
        }
    }

    @Test
    fun `test generatePOITeaser handles timeout`() = runTest {
        // Arrange
        val poi = POI(
            id = "test-poi",
            name = "Test Museum",
            location = Location(0.0, 0.0),
            category = POICategory.MUSEUM,
            description = "Test description"
        )

        coEvery { mockApi.createChatCompletion(any()) } throws java.net.SocketTimeoutException("timeout")

        // Act
        val result = service.generatePOITeaser(poi, maxLength = 200)

        // Assert
        assertTrue("Result should be error", result.isFailure)
        result.onFailure { error ->
            println("❌ Timeout error: ${error.message}")
            assertTrue("Error should mention timeout", error.message?.contains("timed out") == true)
        }
    }

    @Test
    fun `test generatePOITeaser handles API error response`() = runTest {
        // Arrange
        val poi = POI(
            id = "test-poi",
            name = "Test Location",
            location = Location(0.0, 0.0),
            category = POICategory.RESTAURANT,
            description = "Test restaurant"
        )

        val httpException = mockk<retrofit2.HttpException>()
        coEvery { httpException.code() } returns 401
        coEvery { httpException.response() } returns null
        coEvery { mockApi.createChatCompletion(any()) } throws httpException

        // Act
        val result = service.generatePOITeaser(poi, maxLength = 200)

        // Assert
        assertTrue("Result should be error", result.isFailure)
        result.onFailure { error ->
            println("❌ HTTP error: ${error.message}")
            assertTrue("Error should mention xAI API error", error.message?.contains("xAI API error") == true)
            assertTrue("Error should include status code", error.message?.contains("401") == true)
        }
    }

    @Test
    fun `test generatePOIDescription with mock response`() = runTest {
        // Arrange
        val poi = POI(
            id = "test-poi",
            name = "Navy Pier",
            location = Location(41.8919, -87.6051),
            category = POICategory.ENTERTAINMENT,
            description = null // No description - needs AI generation
        )

        val mockResponse = XAIChatResponse(
            id = "test-id",
            objectType = "chat.completion",
            created = System.currentTimeMillis() / 1000,
            model = "grok-beta",
            choices = listOf(
                XAIChoice(
                    index = 0,
                    message = XAIMessage(
                        role = "assistant",
                        content = "Navy Pier is a historic 3,300-foot pier on Chicago's lakefront. Built in 1916, it features restaurants, shops, gardens, and entertainment venues including a iconic Ferris wheel."
                    ),
                    finishReason = "stop"
                )
            ),
            usage = null
        )

        coEvery { mockApi.createChatCompletion(any()) } returns mockResponse

        // Act
        val result = service.generatePOIDescription(poi)

        // Assert
        assertTrue("Result should be success", result.isSuccess)
        result.onSuccess { description ->
            println("✅ Generated description: $description")
            assertTrue("Description should not be empty", description.isNotBlank())
        }
    }
}
