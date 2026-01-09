package com.airoadtrip.domain.service

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.model.NarrationSession
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages audio playback for tour narrations using TextToSpeech.
 */
@Singleton
class AudioPlaybackManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val _currentSession = MutableStateFlow<NarrationSession?>(null)
    val currentSession: Flow<NarrationSession?> = _currentSession.asStateFlow()

    private var textToSpeech: TextToSpeech? = null
    private var isTtsInitialized = false
    private val initializationCallbacks = mutableListOf<() -> Unit>()
    private var onCompletionCallback: (() -> Unit)? = null

    init {
        // Initialize TextToSpeech
        textToSpeech = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech?.language = Locale.US
                isTtsInitialized = true

                // Execute any pending callbacks
                initializationCallbacks.forEach { it() }
                initializationCallbacks.clear()
            }
        }

        // Set up utterance progress listener
        textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                // Narration started
            }

            override fun onDone(utteranceId: String?) {
                // Narration completed - trigger callback
                onCompletionCallback?.invoke()
            }

            override fun onError(utteranceId: String?) {
                // Error occurred - also trigger callback to advance
                onCompletionCallback?.invoke()
            }
        })
    }

    /**
     * Initializes the audio playback system.
     */
    suspend fun initialize(): Result<Unit> {
        return if (isTtsInitialized) {
            Result.Success(Unit)
        } else {
            Result.Success(Unit) // TTS is initializing asynchronously
        }
    }

    /**
     * Plays a narration with the given scope and optional completion callback.
     */
    fun playNarration(narration: String, scope: CoroutineScope, onComplete: (() -> Unit)? = null) {
        onCompletionCallback = onComplete
        scope.launch {
            if (isTtsInitialized) {
                speakNarration(narration)
            } else {
                // Queue the narration to play after initialization
                initializationCallbacks.add {
                    speakNarration(narration)
                }
            }
        }
    }

    /**
     * Speaks the narration using TextToSpeech.
     */
    private fun speakNarration(narration: String) {
        textToSpeech?.speak(
            narration,
            TextToSpeech.QUEUE_FLUSH, // Replace any current speech
            null,
            "narration_${System.currentTimeMillis()}"
        )
    }

    /**
     * Plays a session.
     */
    fun play(session: NarrationSession) {
        _currentSession.value = session.copy(isPlaying = true)
    }

    /**
     * Pauses playback.
     */
    fun pause() {
        textToSpeech?.stop()
        _currentSession.value = _currentSession.value?.copy(isPlaying = false)
    }

    /**
     * Stops playback.
     */
    fun stop() {
        textToSpeech?.stop()
        _currentSession.value = null
    }

    /**
     * Stops playback (alias for stop).
     */
    fun stopPlayback() {
        stop()
    }

    /**
     * Seeks to a position in the current session.
     */
    fun seekTo(position: Long) {
        _currentSession.value = _currentSession.value?.copy(currentPosition = position)
    }

    /**
     * Shuts down the audio playback system.
     */
    fun shutdown() {
        stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        isTtsInitialized = false
    }
}
