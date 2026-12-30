package com.airoadtrip.data.service

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.airoadtrip.domain.service.TextToSpeechService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * The app's single text-to-speech engine (one Android TextToSpeech instance shared by
 * the tour introduction, the driving tour and the Audio Tour screen).
 *
 * On-device speech is free and works offline, which is why narration audio is never
 * synthesized through a paid cloud TTS API.
 */
@Singleton
class AndroidTTSService @Inject constructor(
    @ApplicationContext private val context: Context
) : TextToSpeechService {

    private var tts: TextToSpeech? = null

    @Volatile
    private var isInitialized = false

    private val initMutex = Mutex()

    private val utteranceCallbacks = ConcurrentHashMap<String, (Boolean) -> Unit>()

    companion object {
        private const val TAG = "AndroidTTSService"
    }

    override suspend fun initialize(): Boolean = initMutex.withLock<Boolean> {
        if (isInitialized && tts != null) {
            return@withLock true
        }

        suspendCancellableCoroutine<Boolean> { continuation ->
            try {
                tts = TextToSpeech(context) { status ->
                    isInitialized = status == TextToSpeech.SUCCESS

                    if (isInitialized) {
                        tts?.language = Locale.US
                        setupUtteranceListener()
                        Log.d(TAG, "TTS initialized successfully")
                    } else {
                        Log.e(TAG, "TTS initialization failed with status: $status")
                    }

                    if (continuation.isActive) continuation.resume(isInitialized)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error initializing TTS", e)
                if (continuation.isActive) continuation.resume(false)
            }
        }
    }

    private fun setupUtteranceListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                Log.d(TAG, "TTS started speaking: $utteranceId")
            }

            override fun onDone(utteranceId: String?) {
                Log.d(TAG, "TTS finished speaking: $utteranceId")
                utteranceId?.let { id ->
                    utteranceCallbacks.remove(id)?.invoke(true)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                Log.e(TAG, "TTS error: $utteranceId")
                utteranceId?.let { id ->
                    utteranceCallbacks.remove(id)?.invoke(false)
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                Log.e(TAG, "TTS error: $utteranceId, code: $errorCode")
                utteranceId?.let { id ->
                    utteranceCallbacks.remove(id)?.invoke(false)
                }
            }

            // Called when an utterance is flushed by stop() or replaced by QUEUE_FLUSH
            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                Log.d(TAG, "TTS stopped: $utteranceId (interrupted=$interrupted)")
                utteranceId?.let { id ->
                    utteranceCallbacks.remove(id)?.invoke(false)
                }
            }
        })
    }

    override suspend fun speak(text: String, utteranceId: String): Boolean {
        if (!initialize()) {
            Log.e(TAG, "TTS not initialized")
            return false
        }

        return try {
            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
            }

            val result = tts?.speak(
                text,
                TextToSpeech.QUEUE_FLUSH, // Replace any pending speech
                params,
                utteranceId
            )

            result == TextToSpeech.SUCCESS
        } catch (e: Exception) {
            Log.e(TAG, "Error speaking text", e)
            false
        }
    }

    override suspend fun speakAndAwait(text: String, utteranceId: String): Boolean {
        if (!initialize()) {
            return false
        }

        return suspendCancellableCoroutine { continuation ->
            // Register before speaking so a fast onDone can't be missed
            utteranceCallbacks[utteranceId] = { success ->
                if (continuation.isActive) continuation.resume(success)
            }
            continuation.invokeOnCancellation {
                utteranceCallbacks.remove(utteranceId)
                tts?.stop()
            }

            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
            }
            val result = try {
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
            } catch (e: Exception) {
                Log.e(TAG, "Error speaking text", e)
                TextToSpeech.ERROR
            }

            if (result != TextToSpeech.SUCCESS) {
                utteranceCallbacks.remove(utteranceId)
                if (continuation.isActive) continuation.resume(false)
            }
        }
    }

    override suspend fun stop() {
        try {
            tts?.stop()
            // Release anyone waiting in speakAndAwait (onStop is not guaranteed on every engine)
            val pending = utteranceCallbacks.values.toList()
            utteranceCallbacks.clear()
            pending.forEach { it(false) }
            Log.d(TAG, "TTS stopped")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping TTS", e)
        }
    }

    override fun isSpeaking(): Boolean {
        return tts?.isSpeaking ?: false
    }

    override fun setSpeechRate(rate: Float) {
        val clampedRate = rate.coerceIn(0.1f, 3.0f)
        val result = tts?.setSpeechRate(clampedRate)
        if (result != TextToSpeech.SUCCESS) {
            Log.e(TAG, "Failed to set speech rate to $clampedRate")
        } else {
            Log.d(TAG, "Speech rate set to $clampedRate")
        }
    }

    override fun setPitch(pitch: Float) {
        val clampedPitch = pitch.coerceIn(0.1f, 2.0f)
        val result = tts?.setPitch(clampedPitch)
        if (result != TextToSpeech.SUCCESS) {
            Log.e(TAG, "Failed to set pitch to $clampedPitch")
        } else {
            Log.d(TAG, "Pitch set to $clampedPitch")
        }
    }

    override fun getAvailableLanguages(): List<String> {
        return try {
            tts?.availableLanguages?.map { it.toLanguageTag() } ?: emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Error getting available languages", e)
            emptyList()
        }
    }

    override fun setLanguage(languageCode: String): Boolean {
        return try {
            val locale = Locale.forLanguageTag(languageCode)
            val result = tts?.setLanguage(locale)

            when (result) {
                TextToSpeech.LANG_AVAILABLE,
                TextToSpeech.LANG_COUNTRY_AVAILABLE,
                TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE -> {
                    Log.d(TAG, "Language set to $languageCode")
                    true
                }
                TextToSpeech.LANG_MISSING_DATA -> {
                    Log.e(TAG, "Language data missing for $languageCode")
                    false
                }
                TextToSpeech.LANG_NOT_SUPPORTED -> {
                    Log.e(TAG, "Language not supported: $languageCode")
                    false
                }
                else -> {
                    Log.e(TAG, "Unknown result when setting language: $result")
                    false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error setting language to $languageCode", e)
            false
        }
    }

    override fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
            isInitialized = false
            val pending = utteranceCallbacks.values.toList()
            utteranceCallbacks.clear()
            pending.forEach { it(false) }
            Log.d(TAG, "TTS released")
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing TTS", e)
        }
    }
}
