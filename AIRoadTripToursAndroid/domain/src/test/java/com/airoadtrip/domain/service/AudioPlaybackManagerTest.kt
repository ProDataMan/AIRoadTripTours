package com.airoadtrip.domain.service

import com.airoadtrip.core.utils.Result
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for AudioPlaybackManager (delegates to the shared TTS engine).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AudioPlaybackManagerTest {

    private val ttsService = mockk<TextToSpeechService>(relaxed = true)
    private val manager = AudioPlaybackManager(ttsService)

    @Test
    fun `initialize reports engine availability`() = runTest {
        coEvery { ttsService.initialize() } returns true
        assertTrue(manager.initialize() is Result.Success)

        coEvery { ttsService.initialize() } returns false
        assertTrue(manager.initialize() is Result.Error)
    }

    @Test
    fun `completion callback runs after narration finishes`() = runTest {
        coEvery { ttsService.speakAndAwait(any(), any()) } returns true
        var completed = 0
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))

        manager.playNarration("Hello", scope) { completed++ }

        assertEquals(1, completed)
        coVerify { ttsService.speakAndAwait("Hello", any()) }
    }

    @Test
    fun `completion callback does not run after stop`() = runTest {
        val speaking = CompletableDeferred<Boolean>()
        coEvery { ttsService.speakAndAwait(any(), any()) } coAnswers { speaking.await() }
        var completed = 0
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))

        manager.playNarration("Hello", scope) { completed++ }
        manager.stopPlayback()
        speaking.complete(false)

        assertEquals(0, completed)
    }
}
