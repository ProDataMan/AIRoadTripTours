package com.airoadtrip.data.ai

import android.util.Log
import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.data.BuildConfig
import com.airoadtrip.domain.repository.AIService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Diagnostic utility for testing AI service connectivity and functionality.
 *
 * Use this to troubleshoot xAI API issues by running systematic tests.
 */
@Singleton
class AIServiceDiagnostics @Inject constructor(
    private val aiService: AIService
) {
    companion object {
        private const val TAG = "AIServiceDiag"
    }

    /**
     * Runs comprehensive diagnostics on the AI service.
     * Returns a detailed diagnostic report.
     */
    suspend fun runDiagnostics(): DiagnosticReport = withContext(Dispatchers.IO) {
        val report = DiagnosticReport()

        Log.i(TAG, "========================================")
        Log.i(TAG, "AI SERVICE DIAGNOSTICS")
        Log.i(TAG, "========================================")

        // Test 1: Check API key configuration
        report.apiKeyConfigured = checkApiKeyConfiguration()

        // Test 2: Test simple POI teaser generation
        report.teaserGenerationResult = testPOITeaserGeneration()

        // Test 3: Test POI description generation
        report.descriptionGenerationResult = testPOIDescriptionGeneration()

        // Test 4: Test tour introduction generation
        report.tourIntroductionResult = testTourIntroductionGeneration()

        // Print summary
        printDiagnosticSummary(report)

        return@withContext report
    }

    /**
     * Check if API keys are properly configured.
     */
    private fun checkApiKeyConfiguration(): Boolean {
        Log.i(TAG, "")
        Log.i(TAG, "Test 1: API Key Configuration")
        Log.i(TAG, "------------------------------")

        val xaiKey = BuildConfig.XAI_API_KEY
        val openAiKey = BuildConfig.OPENAI_API_KEY

        Log.i(TAG, "XAI API Key configured: ${xaiKey.isNotBlank()}")
        if (xaiKey.isNotBlank()) {
            Log.i(TAG, "XAI API Key: ${xaiKey.take(20)}...${xaiKey.takeLast(4)}")
        } else {
            Log.e(TAG, "❌ XAI API Key is missing or empty!")
        }

        Log.i(TAG, "OpenAI API Key configured: ${openAiKey.isNotBlank()}")
        if (openAiKey.isNotBlank()) {
            Log.i(TAG, "OpenAI API Key: ${openAiKey.take(20)}...${openAiKey.takeLast(4)}")
        }

        val configured = xaiKey.isNotBlank() || openAiKey.isNotBlank()
        if (configured) {
            Log.i(TAG, "✅ API keys are configured")
        } else {
            Log.e(TAG, "❌ No API keys configured!")
        }

        return configured
    }

    /**
     * Test POI teaser generation with a real API call.
     */
    private suspend fun testPOITeaserGeneration(): TestResult {
        Log.i(TAG, "")
        Log.i(TAG, "Test 2: POI Teaser Generation")
        Log.i(TAG, "------------------------------")

        val testPOI = POI(
            id = "diagnostic-test-1",
            name = "Lincoln Park",
            location = Location(41.9292, -87.6339),
            category = POICategory.PARK,
            description = "A large urban park in Chicago with a free zoo, gardens, and lakefront trails."
        )

        Log.i(TAG, "Testing with POI: ${testPOI.name}")
        Log.i(TAG, "Category: ${testPOI.category.displayName}")
        Log.i(TAG, "Has description: ${testPOI.description != null}")

        return try {
            val startTime = System.currentTimeMillis()
            val result = aiService.generatePOITeaser(testPOI, maxLength = 200)
            val duration = System.currentTimeMillis() - startTime

            result.fold(
                onSuccess = { narration ->
                    Log.i(TAG, "✅ SUCCESS in ${duration}ms")
                    Log.i(TAG, "Generated narration:")
                    Log.i(TAG, "\"$narration\"")
                    Log.i(TAG, "Length: ${narration.length} characters")
                    TestResult.Success(narration, duration)
                },
                onFailure = { error ->
                    Log.e(TAG, "❌ FAILED in ${duration}ms")
                    Log.e(TAG, "Error type: ${error.javaClass.simpleName}")
                    Log.e(TAG, "Error message: ${error.message}")
                    error.cause?.let { cause ->
                        Log.e(TAG, "Cause: ${cause.javaClass.simpleName} - ${cause.message}")
                    }
                    TestResult.Failure(error.message ?: "Unknown error", duration)
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "❌ EXCEPTION: ${e.javaClass.simpleName}")
            Log.e(TAG, "Message: ${e.message}")
            e.printStackTrace()
            TestResult.Failure(e.message ?: "Unknown exception", 0)
        }
    }

    /**
     * Test POI description generation (for POIs without descriptions).
     */
    private suspend fun testPOIDescriptionGeneration(): TestResult {
        Log.i(TAG, "")
        Log.i(TAG, "Test 3: POI Description Generation")
        Log.i(TAG, "-----------------------------------")

        val testPOI = POI(
            id = "diagnostic-test-2",
            name = "Navy Pier",
            location = Location(41.8919, -87.6051),
            category = POICategory.ENTERTAINMENT,
            description = null // No description - should generate one
        )

        Log.i(TAG, "Testing with POI: ${testPOI.name}")
        Log.i(TAG, "Category: ${testPOI.category.displayName}")
        Log.i(TAG, "Has description: ${testPOI.description != null}")

        return try {
            val startTime = System.currentTimeMillis()
            val result = aiService.generatePOIDescription(testPOI)
            val duration = System.currentTimeMillis() - startTime

            result.fold(
                onSuccess = { description ->
                    Log.i(TAG, "✅ SUCCESS in ${duration}ms")
                    Log.i(TAG, "Generated description:")
                    Log.i(TAG, "\"$description\"")
                    Log.i(TAG, "Length: ${description.length} characters")
                    TestResult.Success(description, duration)
                },
                onFailure = { error ->
                    Log.e(TAG, "❌ FAILED in ${duration}ms")
                    Log.e(TAG, "Error type: ${error.javaClass.simpleName}")
                    Log.e(TAG, "Error message: ${error.message}")
                    error.cause?.let { cause ->
                        Log.e(TAG, "Cause: ${cause.javaClass.simpleName} - ${cause.message}")
                    }
                    TestResult.Failure(error.message ?: "Unknown error", duration)
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "❌ EXCEPTION: ${e.javaClass.simpleName}")
            Log.e(TAG, "Message: ${e.message}")
            e.printStackTrace()
            TestResult.Failure(e.message ?: "Unknown exception", 0)
        }
    }

    /**
     * Test tour introduction generation.
     */
    private suspend fun testTourIntroductionGeneration(): TestResult {
        Log.i(TAG, "")
        Log.i(TAG, "Test 4: Tour Introduction Generation")
        Log.i(TAG, "-------------------------------------")

        val testPOIs = listOf(
            POI(
                id = "test-1",
                name = "Millennium Park",
                location = Location(41.8826, -87.6226),
                category = POICategory.PARK,
                description = "Downtown park famous for Cloud Gate sculpture"
            ),
            POI(
                id = "test-2",
                name = "Art Institute of Chicago",
                location = Location(41.8796, -87.6237),
                category = POICategory.MUSEUM,
                description = "World-renowned art museum"
            )
        )

        Log.i(TAG, "Testing with ${testPOIs.size} POIs")
        testPOIs.forEach { poi ->
            Log.i(TAG, "  - ${poi.name} (${poi.category.displayName})")
        }

        return try {
            val startTime = System.currentTimeMillis()
            val result = aiService.generateTourIntroduction(
                tourName = "Diagnostic Test Tour",
                pois = testPOIs,
                userInterests = listOf("history", "art")
            )
            val duration = System.currentTimeMillis() - startTime

            result.fold(
                onSuccess = { introduction ->
                    Log.i(TAG, "✅ SUCCESS in ${duration}ms")
                    Log.i(TAG, "Generated introduction:")
                    Log.i(TAG, "\"$introduction\"")
                    Log.i(TAG, "Length: ${introduction.length} characters")
                    TestResult.Success(introduction, duration)
                },
                onFailure = { error ->
                    Log.e(TAG, "❌ FAILED in ${duration}ms")
                    Log.e(TAG, "Error type: ${error.javaClass.simpleName}")
                    Log.e(TAG, "Error message: ${error.message}")
                    error.cause?.let { cause ->
                        Log.e(TAG, "Cause: ${cause.javaClass.simpleName} - ${cause.message}")
                    }
                    TestResult.Failure(error.message ?: "Unknown error", duration)
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "❌ EXCEPTION: ${e.javaClass.simpleName}")
            Log.e(TAG, "Message: ${e.message}")
            e.printStackTrace()
            TestResult.Failure(e.message ?: "Unknown exception", 0)
        }
    }

    /**
     * Print diagnostic summary.
     */
    private fun printDiagnosticSummary(report: DiagnosticReport) {
        Log.i(TAG, "")
        Log.i(TAG, "========================================")
        Log.i(TAG, "DIAGNOSTIC SUMMARY")
        Log.i(TAG, "========================================")

        val passed = mutableListOf<String>()
        val failed = mutableListOf<String>()

        if (report.apiKeyConfigured) {
            passed.add("API Key Configuration")
        } else {
            failed.add("API Key Configuration")
        }

        when (report.teaserGenerationResult) {
            is TestResult.Success -> passed.add("POI Teaser Generation")
            is TestResult.Failure -> failed.add("POI Teaser Generation")
        }

        when (report.descriptionGenerationResult) {
            is TestResult.Success -> passed.add("POI Description Generation")
            is TestResult.Failure -> failed.add("POI Description Generation")
        }

        when (report.tourIntroductionResult) {
            is TestResult.Success -> passed.add("Tour Introduction Generation")
            is TestResult.Failure -> failed.add("Tour Introduction Generation")
        }

        Log.i(TAG, "Tests Passed: ${passed.size}")
        passed.forEach { Log.i(TAG, "  ✅ $it") }

        Log.i(TAG, "Tests Failed: ${failed.size}")
        failed.forEach { Log.e(TAG, "  ❌ $it") }

        if (failed.isEmpty()) {
            Log.i(TAG, "")
            Log.i(TAG, "🎉 ALL TESTS PASSED! AI service is working correctly.")
        } else {
            Log.e(TAG, "")
            Log.e(TAG, "⚠️ SOME TESTS FAILED. Check the logs above for details.")
        }

        Log.i(TAG, "========================================")
    }
}

/**
 * Diagnostic report containing test results.
 */
data class DiagnosticReport(
    var apiKeyConfigured: Boolean = false,
    var teaserGenerationResult: TestResult = TestResult.Failure("Not run", 0),
    var descriptionGenerationResult: TestResult = TestResult.Failure("Not run", 0),
    var tourIntroductionResult: TestResult = TestResult.Failure("Not run", 0)
)

/**
 * Result of a diagnostic test.
 */
sealed class TestResult {
    data class Success(val content: String, val durationMs: Long) : TestResult()
    data class Failure(val error: String, val durationMs: Long) : TestResult()
}
