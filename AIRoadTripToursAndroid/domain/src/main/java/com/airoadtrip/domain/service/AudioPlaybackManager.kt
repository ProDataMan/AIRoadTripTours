package com.airoadtrip.domain.service

import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.model.NarrationSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Plays one narration at a time with a completion callback (used by the tour
 * introduction sequence).
 *
 * Delegates to the shared [TextToSpeechService] engine rather than owning its own
 * TextToSpeech instance.
 */
@Singleton
class AudioPlaybackManager @Inject constructor(
    private val ttsService: TextToSpeechService
) {

    private val _currentSession = MutableStateFlow<NarrationSession?>(null)
    val currentSession: Flow<NarrationSession?> = _currentSession.asStateFlow()

    private var playbackJob: Job? = null

    @Volatile
    private var stopRequested = false

    /**
     * Initializes the audio playback system.
     */
    suspend fun initialize(): Result<Unit> {
        return if (ttsService.initialize()) {
            Result.Success(Unit)
        } else {
            Result.Error(IllegalStateException("Text-to-speech engine unavailable"))
        }
    }

    /**
     * Plays a narration, replacing anything currently playing.
     *
     * [onComplete] runs when the narration finishes or fails, but not when playback
     * was stopped, so sequences can auto-advance without restarting after a cancel.
     */
    fun playNarration(narration: String, scope: CoroutineScope, onComplete: (() -> Unit)? = null) {
        playbackJob?.cancel()
        stopRequested = false
        playbackJob = scope.launch {
            ttsService.speakAndAwait(narration, "narration_${System.currentTimeMillis()}")
            if (isActive && !stopRequested) {
                onComplete?.invoke()
            }
        }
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
        stopSpeech()
        _currentSession.value = _currentSession.value?.copy(isPlaying = false)
    }

    /**
     * Stops playback.
     */
    fun stop() {
        stopSpeech()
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
     * Stops playback. The shared TTS engine stays alive for other features.
     */
    fun shutdown() {
        stop()
    }

    private fun stopSpeech() {
        stopRequested = true
        playbackJob?.cancel()
        playbackJob = null
    }
}
