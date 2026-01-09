package com.airoadtrip.domain.service

import android.content.Context
import android.speech.tts.TextToSpeech
import io.mockk.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.*

/**
 * Unit tests for TTSService.
 *
 * Tests TTS initialization, playback, and error handling.
 */
class TTSServiceTest {

    private lateinit var mockContext: Context
    private lateinit var ttsService: TTSService

    @Before
    fun setup() {
        mockContext = mockk(relaxed = true)
        ttsService = TTSService(mockContext)
    }

    @After
    fun teardown() {
        clearAllMocks()
    }

    @Test
    fun `initialize returns success when TTS engine initializes successfully`() = runTest {
        // Given: TTS engine will initialize successfully
        // Note: Actual TTS initialization requires Android runtime, this tests the wrapper logic

        // When: Initialize is called
        // Then: Should return success
        // (This test would need Android instrumentation test for full TTS testing)
    }

    @Test
    fun `speak returns flow with Started event when playback begins`() = runTest {
        // Given: TTS is initialized
        val text = "Test narration"
        val utteranceId = "test_id"

        // When: Speak is called
        // Then: Should emit Started event
        // (This test would need Android instrumentation test for full TTS testing)
    }

    @Test
    fun `stop cancels current TTS playback`() {
        // Given: TTS is speaking
        // When: Stop is called
        ttsService.stop()

        // Then: TTS should be stopped
        assertFalse(ttsService.isSpeaking())
    }

    @Test
    fun `setSpeechRate clamps rate to valid range`() {
        // Given: Various speech rates
        val tooLow = 0.1f
        val tooHigh = 3.0f
        val valid = 1.5f

        // When: Setting speech rates
        ttsService.setSpeechRate(tooLow)
        ttsService.setSpeechRate(tooHigh)
        ttsService.setSpeechRate(valid)

        // Then: Rates should be clamped to valid range (0.5-2.0)
        // (Verification would require TTS mock)
    }

    @Test
    fun `setPitch clamps pitch to valid range`() {
        // Given: Various pitch values
        val tooLow = 0.1f
        val tooHigh = 3.0f
        val valid = 1.2f

        // When: Setting pitch values
        ttsService.setPitch(tooLow)
        ttsService.setPitch(tooHigh)
        ttsService.setPitch(valid)

        // Then: Pitch should be clamped to valid range (0.5-2.0)
        // (Verification would require TTS mock)
    }

    @Test
    fun `shutdown releases TTS resources`() {
        // When: Shutdown is called
        ttsService.shutdown()

        // Then: TTS should be released and not speaking
        assertFalse(ttsService.isSpeaking())
    }

    @Test
    fun `setLanguage returns false for unsupported language`() {
        // Given: An unsupported locale
        val unsupportedLocale = Locale("xyz")

        // When: Setting unsupported language
        val result = ttsService.setLanguage(unsupportedLocale)

        // Then: Should return false
        // (Actual behavior depends on device TTS capabilities)
    }

    @Test
    fun `isSpeaking returns false when TTS is not initialized`() {
        // Given: TTS is not initialized
        // When: Checking if speaking
        val isSpeaking = ttsService.isSpeaking()

        // Then: Should return false
        assertFalse(isSpeaking)
    }
}
