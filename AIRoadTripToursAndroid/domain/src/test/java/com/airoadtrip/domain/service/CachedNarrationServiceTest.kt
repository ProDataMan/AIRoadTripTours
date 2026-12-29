package com.airoadtrip.domain.service

import com.airoadtrip.core.models.AIGenerationResult
import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.core.models.POINarration
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.repository.AIService
import com.airoadtrip.domain.repository.NarrationRepository
import com.airoadtrip.domain.repository.NarrationStats
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CachedNarrationServiceTest {

    private val aiService = mockk<AIService>()
    private val repository = mockk<NarrationRepository>(relaxed = true)
    private val usageTracker = mockk<UsageTracker>(relaxed = true)
    private val service = CachedNarrationService(aiService, repository, usageTracker)

    private val poi = POI(
        id = "poi-1",
        name = "Old Mill",
        location = Location(40.0, -105.0),
        category = POICategory.HISTORIC
    )

    @Test
    fun `parses summary and detail sections`() {
        val (summary, detail) = service.parseNarration(
            "SUMMARY: Built in 1872, it ground flour for the whole valley.\nDETAIL: The mill was built by settlers. It ran on water power until 1950."
        )
        assertEquals("Built in 1872, it ground flour for the whole valley.", summary)
        assertEquals("The mill was built by settlers. It ran on water power until 1950.", detail)
    }

    @Test
    fun `falls back to first sentences when format is ignored`() {
        val (summary, detail) = service.parseNarration("First fact. Second fact. Third fact.")
        assertEquals("First fact. Second fact.", summary)
        assertEquals("First fact. Second fact. Third fact.", detail)
    }

    @Test
    fun `reuses cached narration without calling AI and records the saving`() = runTest {
        val cached = POINarration(
            poiId = poi.id,
            poiName = poi.name,
            summaryText = "Summary",
            detailText = "Detail",
            detailCost = 0.02,
            modelUsed = "grok-4"
        )
        coEvery { repository.getNarrationStats(poi.id) } returns Result.Success(
            NarrationStats(cached, verifiedFactsCount = 0, unverifiedFactsCount = 0, totalFacts = 0, averageFactScore = 0.0)
        )

        val result = service.getNarration(poi)

        assertEquals(cached, (result as Result.Success).data)
        coVerify(exactly = 0) { aiService.generateCompletionWithUsage(any(), any(), any(), any()) }
        coVerify { repository.recordNarrationUsage(cached.id) }
        verify { usageTracker.record(match { it.cacheHit && it.savedUsd == 0.02 }) }
    }

    @Test
    fun `generates once with a single AI call and saves the result`() = runTest {
        coEvery { repository.getNarrationStats(poi.id) } returns Result.Success(
            NarrationStats(null, verifiedFactsCount = 0, unverifiedFactsCount = 0, totalFacts = 0, averageFactScore = 0.0)
        )
        coEvery { repository.getVerifiedFacts(poi.id) } returns Result.Success(emptyList())
        coEvery { aiService.generateCompletionWithUsage(any(), any(), any(), any()) } returns Result.Success(
            AIGenerationResult(
                text = "SUMMARY: A hook.\nDETAIL: The full story.",
                inputTokens = 200,
                outputTokens = 400,
                modelUsed = "grok-4",
                durationSeconds = 1.0
            )
        )

        val narration = (service.getNarration(poi) as Result.Success).data

        assertEquals("A hook.", narration.summaryText)
        assertEquals("The full story.", narration.detailText)
        assertTrue(narration.totalCost > 0)
        coVerify(exactly = 1) { aiService.generateCompletionWithUsage(any(), any(), any(), any()) }
        coVerify { repository.saveNarration(narration) }
    }

    @Test
    fun `returns local narration when AI fails and does not cache it`() = runTest {
        coEvery { repository.getNarrationStats(poi.id) } returns Result.Success(
            NarrationStats(null, verifiedFactsCount = 0, unverifiedFactsCount = 0, totalFacts = 0, averageFactScore = 0.0)
        )
        coEvery { repository.getVerifiedFacts(poi.id) } returns Result.Success(emptyList())
        coEvery { aiService.generateCompletionWithUsage(any(), any(), any(), any()) } returns
            Result.Error(Exception("offline"))

        val narration = (service.getNarration(poi) as Result.Success).data

        assertTrue(service.isLocalFallback(narration))
        coVerify(exactly = 0) { repository.saveNarration(any()) }
    }

    @Test
    fun `usage alone never triggers regeneration`() {
        val heavilyUsed = POINarration(
            poiId = poi.id,
            poiName = poi.name,
            summaryText = "s",
            detailText = "d",
            usageCount = 500,
            lastRegeneratedAt = java.util.Date(0)
        )
        assertEquals(false, heavilyUsed.shouldRegenerate(0, 0, userWantsUnverified = false))
        assertEquals(true, heavilyUsed.shouldRegenerate(verifiedFactsCount = 1, unverifiedFactsCount = 0, userWantsUnverified = false))
    }
}
