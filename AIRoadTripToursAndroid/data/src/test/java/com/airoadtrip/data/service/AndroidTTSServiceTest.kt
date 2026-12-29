package com.airoadtrip.data.service

import android.content.Context
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AndroidTTSService before the speech engine has started. Speaking itself needs a device
 * or emulator, so it isn't covered here.
 */
class AndroidTTSServiceTest {

    private val service = AndroidTTSService(mockk<Context>(relaxed = true))

    @Test
    fun `is not speaking before initialization`() {
        assertFalse(service.isSpeaking())
    }

    @Test
    fun `stop is safe before initialization`() = runTest {
        service.stop()
        assertFalse(service.isSpeaking())
    }

    @Test
    fun `release is safe before initialization and can be repeated`() {
        service.release()
        service.release()
        assertFalse(service.isSpeaking())
    }

    @Test
    fun `settings are ignored before initialization`() {
        service.setSpeechRate(99f)
        service.setPitch(-1f)
        assertFalse(service.setLanguage("en-US"))
        assertTrue(service.getAvailableLanguages().isEmpty())
    }
}
