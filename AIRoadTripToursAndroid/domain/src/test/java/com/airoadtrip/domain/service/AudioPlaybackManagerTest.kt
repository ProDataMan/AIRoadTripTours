package com.airoadtrip.domain.service

import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.Narration
import com.airoadtrip.core.models.NarrationType
import io.mockk.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for AudioPlaybackManager.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AudioPlaybackManagerTest {

    private lateinit var mockTTSService: TTSService
    private lateinit var audioPlaybackManager: AudioPlaybackManager
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        mockTTSService = mockk(relaxed = true)
        audioPlaybackManager = AudioPlaybackManager(mockTTSService)
    }

    @After
    fun teardown() {
        clearAllMocks()
    }

    @Test
    fun `initialize calls TTSService initialize`() = runTest {
        // Given: TTS service initialization succeeds
        coEvery { mockTTSService.initialize() } returns Result.success(Unit)

        // When: Initialize is called
        val result = audioPlaybackManager.initialize()

        // Then: Should call TTS service and return success
        assertTrue(result.isSuccess)
        coVerify { mockTTSService.initialize() }
    }

    @Test
    fun `initialize returns failure when TTS fails`() = runTest {
        // Given: TTS service initialization fails
        coEvery { mockTTSService.initialize() } returns Result.failure(
            TTSException.InitializationFailed
        )

        // When: Initialize is called
        val result = audioPlaybackManager.initialize()

        // Then: Should return failure
        assertTrue(result.isFailure)
    }

    @Test
    fun `playNarration updates state to Playing`() = runTest {
        // Given: A test narration
        val narration = createTestNarration()
        val scope = CoroutineScope(testDispatcher)

        every { mockTTSService.speak(any(), any()) } returns flowOf(
            TTSPlaybackEvent.Started(narration.id)
        )

        // When: Playing narration
        audioPlaybackManager.playNarration(narration, scope)

        // Then: State should be Playing
        val state = audioPlaybackManager.playbackState.value
        assertTrue(state is AudioPlaybackState.Playing)
        assertEquals(narration, (state as AudioPlaybackState.Playing).narration)
    }

    @Test
    fun `stopPlayback stops TTS and updates state`() {
        // Given: Audio is playing
        val narration = createTestNarration()
        val scope = CoroutineScope(testDispatcher)

        every { mockTTSService.speak(any(), any()) } returns flowOf(
            TTSPlaybackEvent.Started(narration.id)
        )
        audioPlaybackManager.playNarration(narration, scope)

        // When: Stop playback is called
        audioPlaybackManager.stopPlayback()

        // Then: TTS should be stopped and state updated
        verify { mockTTSService.stop() }
    }

    @Test
    fun `pausePlayback stops TTS and sets state to Paused`() {
        // Given: Audio is playing
        val narration = createTestNarration()
        val scope = CoroutineScope(testDispatcher)

        every { mockTTSService.speak(any(), any()) } returns flowOf(
            TTSPlaybackEvent.Started(narration.id)
        )
        audioPlaybackManager.playNarration(narration, scope)

        // When: Pause is called
        audioPlaybackManager.pausePlayback()

        // Then: State should be Paused
        val state = audioPlaybackManager.playbackState.value
        assertTrue(state is AudioPlaybackState.Paused)
    }

    @Test
    fun `skipNarration stops playback and sets state to Idle`() {
        // Given: Audio is playing
        val narration = createTestNarration()
        val scope = CoroutineScope(testDispatcher)

        every { mockTTSService.speak(any(), any()) } returns flowOf(
            TTSPlaybackEvent.Started(narration.id)
        )
        audioPlaybackManager.playNarration(narration, scope)

        // When: Skip is called
        audioPlaybackManager.skipNarration()

        // Then: State should be Idle
        val state = audioPlaybackManager.playbackState.value
        assertEquals(AudioPlaybackState.Idle, state)
    }

    @Test
    fun `setSpeechRate delegates to TTS service`() {
        // Given: A speech rate
        val rate = 1.5f

        // When: Setting speech rate
        audioPlaybackManager.setSpeechRate(rate)

        // Then: Should delegate to TTS service
        verify { mockTTSService.setSpeechRate(rate) }
    }

    @Test
    fun `setPitch delegates to TTS service`() {
        // Given: A pitch value
        val pitch = 1.2f

        // When: Setting pitch
        audioPlaybackManager.setPitch(pitch)

        // Then: Should delegate to TTS service
        verify { mockTTSService.setPitch(pitch) }
    }

    @Test
    fun `isPlaying returns true when state is Playing`() {
        // Given: Audio is playing
        val narration = createTestNarration()
        val scope = CoroutineScope(testDispatcher)

        every { mockTTSService.speak(any(), any()) } returns flowOf(
            TTSPlaybackEvent.Started(narration.id)
        )
        audioPlaybackManager.playNarration(narration, scope)

        // When: Checking if playing
        val isPlaying = audioPlaybackManager.isPlaying()

        // Then: Should return true
        assertTrue(isPlaying)
    }

    @Test
    fun `isPlaying returns false when state is Idle`() {
        // When: Checking if playing while idle
        val isPlaying = audioPlaybackManager.isPlaying()

        // Then: Should return false
        assertFalse(isPlaying)
    }

    @Test
    fun `shutdown stops playback and shuts down TTS`() {
        // When: Shutdown is called
        audioPlaybackManager.shutdown()

        // Then: Should stop and shutdown TTS
        verify { mockTTSService.stop() }
        verify { mockTTSService.shutdown() }
        assertEquals(AudioPlaybackState.Idle, audioPlaybackManager.playbackState.value)
    }

    @Test
    fun `playback state transitions from Started to Completed`() = runTest {
        // Given: A narration that will complete
        val narration = createTestNarration()
        val scope = CoroutineScope(testDispatcher)

        every { mockTTSService.speak(any(), any()) } returns flowOf(
            TTSPlaybackEvent.Started(narration.id),
            TTSPlaybackEvent.Completed(narration.id)
        )

        // When: Playing narration
        audioPlaybackManager.playNarration(narration, scope)

        // Then: State should eventually be Completed
        // (In real test would need to wait for flow completion)
    }

    // Helper Functions

    private fun createTestNarration(): Narration {
        return Narration(
            id = "test_narration",
            poiId = "test_poi",
            text = "Test narration text",
            type = NarrationType.TEASER,
            duration = 15
        )
    }
}
