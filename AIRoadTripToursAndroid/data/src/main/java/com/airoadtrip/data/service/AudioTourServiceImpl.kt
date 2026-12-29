package com.airoadtrip.data.service

import android.util.Log
import com.airoadtrip.domain.model.AudioNarrationSession
import com.airoadtrip.domain.model.AudioTourState
import com.airoadtrip.domain.model.PlaybackState
import com.airoadtrip.domain.service.AudioTourService
import com.airoadtrip.domain.service.TextToSpeechService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of AudioTourService that manages audio tour playback.
 * Coordinates TTS synthesis, playback state, and session management.
 */
@Singleton
class AudioTourServiceImpl @Inject constructor(
    private val ttsService: TextToSpeechService
) : AudioTourService {

    private val _tourState = MutableStateFlow(AudioTourState())
    override val tourState: StateFlow<AudioTourState> = _tourState.asStateFlow()

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var playbackJob: Job? = null
    private var elapsedTimeJob: Job? = null

    private var playbackSpeed: Float = 1.0f
    private var startTimeMillis: Long = 0L

    companion object {
        private const val TAG = "AudioTourServiceImpl"
    }

    init {
        // Initialize TTS service
        serviceScope.launch {
            val initialized = ttsService.initialize()
            if (!initialized) {
                Log.e(TAG, "Failed to initialize TTS service")
                updateState { it.updatePlaybackState(PlaybackState.ERROR) }
            }
        }
    }

    override suspend fun prepareTour(
        sessions: List<AudioNarrationSession>,
        enableLocationTriggers: Boolean
    ): Boolean {
        return try {
            if (sessions.isEmpty()) {
                Log.e(TAG, "Cannot prepare tour with empty sessions")
                return false
            }

            Log.d(TAG, "Preparing tour with ${sessions.size} sessions")

            // Calculate total duration (estimate 150 words per minute)
            val totalDuration = sessions.sumOf { session ->
                val wordCount = session.getFullNarrationText().split("\\s+".toRegex()).size
                (wordCount / 150.0 * 60).toInt() // seconds
            }

            updateState {
                AudioTourState(
                    sessions = sessions,
                    currentSessionIndex = 0,
                    playbackState = PlaybackState.READY,
                    totalDurationSeconds = totalDuration,
                    elapsedSeconds = 0,
                    isLocationBased = enableLocationTriggers
                )
            }

            Log.d(TAG, "Tour prepared successfully")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error preparing tour", e)
            updateState { it.updatePlaybackState(PlaybackState.ERROR) }
            false
        }
    }

    override suspend fun play() {
        val currentSession = _tourState.value.getCurrentSession()
        if (currentSession == null) {
            Log.e(TAG, "Cannot play: no current session")
            return
        }

        when (_tourState.value.playbackState) {
            PlaybackState.PAUSED -> resume()
            PlaybackState.READY, PlaybackState.IDLE -> startPlayback()
            PlaybackState.PLAYING -> Log.d(TAG, "Already playing")
            else -> Log.w(TAG, "Cannot play from state: ${_tourState.value.playbackState}")
        }
    }

    private suspend fun startPlayback() {
        val currentSession = _tourState.value.getCurrentSession() ?: return

        updateState { it.updatePlaybackState(PlaybackState.PLAYING) }

        playbackJob?.cancel()
        playbackJob = serviceScope.launch {
            try {
                Log.d(TAG, "Starting playback for: ${currentSession.poiName}")

                // Apply speech rate
                ttsService.setSpeechRate(playbackSpeed)

                // Start speaking
                val narrationText = currentSession.getFullNarrationText()
                val utteranceId = "poi_${currentSession.poiId}_${System.currentTimeMillis()}"

                startTimeMillis = System.currentTimeMillis()
                startElapsedTimeTracking()

                val finished = ttsService.speakAndAwait(narrationText, utteranceId)

                if (!finished) {
                    // Speech failed or another feature took over the shared TTS engine
                    Log.w(TAG, "Narration did not finish for ${currentSession.poiName}")
                    updateState { it.updatePlaybackState(PlaybackState.PAUSED) }
                    return@launch
                }

                // Mark session as played
                markCurrentSessionAsPlayed()

                // Auto-advance to next session if available
                if (_tourState.value.hasMoreSessions()) {
                    delay(1000) // Brief pause between sessions
                    skipToNext()
                } else {
                    // Tour completed
                    updateState { it.updatePlaybackState(PlaybackState.COMPLETED) }
                    Log.d(TAG, "Tour completed")
                }

            } catch (e: CancellationException) {
                Log.d(TAG, "Playback cancelled")
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error during playback", e)
                updateState { it.updatePlaybackState(PlaybackState.ERROR) }
            } finally {
                stopElapsedTimeTracking()
            }
        }
    }

    override suspend fun pause() {
        if (_tourState.value.playbackState != PlaybackState.PLAYING) {
            Log.w(TAG, "Cannot pause: not playing")
            return
        }

        playbackJob?.cancel()
        stopElapsedTimeTracking()
        ttsService.stop()

        updateState { it.updatePlaybackState(PlaybackState.PAUSED) }
        Log.d(TAG, "Playback paused")
    }

    override suspend fun resume() {
        if (_tourState.value.playbackState != PlaybackState.PAUSED) {
            Log.w(TAG, "Cannot resume: not paused")
            return
        }

        // Resume by restarting the current session
        startPlayback()
    }

    override suspend fun stop() {
        Log.d(TAG, "Stopping tour")

        playbackJob?.cancel()
        stopElapsedTimeTracking()
        ttsService.stop()

        updateState { AudioTourState() }
    }

    override suspend fun skipToNext(): Boolean {
        if (!_tourState.value.hasMoreSessions()) {
            Log.d(TAG, "No next session to skip to")
            return false
        }

        val wasPlaying = _tourState.value.playbackState == PlaybackState.PLAYING

        // Stop current playback
        playbackJob?.cancel()
        stopElapsedTimeTracking()
        ttsService.stop()

        // Move to next session
        updateState { it.moveToNextSession() }

        Log.d(TAG, "Skipped to next session (index: ${_tourState.value.currentSessionIndex})")

        // Auto-play if was playing
        if (wasPlaying) {
            startPlayback()
        }

        return true
    }

    override suspend fun skipToPrevious(): Boolean {
        if (_tourState.value.currentSessionIndex == 0) {
            Log.d(TAG, "Already at first session")
            return false
        }

        val wasPlaying = _tourState.value.playbackState == PlaybackState.PLAYING

        // Stop current playback
        playbackJob?.cancel()
        stopElapsedTimeTracking()
        ttsService.stop()

        // Move to previous session
        updateState { it.moveToPreviousSession() }

        Log.d(TAG, "Skipped to previous session (index: ${_tourState.value.currentSessionIndex})")

        // Auto-play if was playing
        if (wasPlaying) {
            startPlayback()
        }

        return true
    }

    override suspend fun jumpToSession(index: Int): Boolean {
        val sessions = _tourState.value.sessions
        if (index < 0 || index >= sessions.size) {
            Log.e(TAG, "Invalid session index: $index")
            return false
        }

        val wasPlaying = _tourState.value.playbackState == PlaybackState.PLAYING

        // Stop current playback
        playbackJob?.cancel()
        stopElapsedTimeTracking()
        ttsService.stop()

        // Jump to session
        updateState {
            it.copy(currentSessionIndex = index, elapsedSeconds = 0)
        }

        Log.d(TAG, "Jumped to session $index")

        // Auto-play if was playing
        if (wasPlaying) {
            startPlayback()
        }

        return true
    }

    override suspend fun setPlaybackSpeed(speed: Float) {
        playbackSpeed = speed.coerceIn(0.5f, 2.0f)
        ttsService.setSpeechRate(playbackSpeed)
        Log.d(TAG, "Playback speed set to $playbackSpeed")
    }

    override fun getCurrentPosition(): Int {
        return _tourState.value.elapsedSeconds
    }

    override fun getCurrentSessionDuration(): Int {
        return _tourState.value.getCurrentSession()?.durationSeconds ?: 0
    }

    override fun isPlaying(): Boolean {
        return _tourState.value.playbackState == PlaybackState.PLAYING
    }

    override fun isPrepared(): Boolean {
        return _tourState.value.playbackState != PlaybackState.IDLE
    }

    override fun release() {
        playbackJob?.cancel()
        stopElapsedTimeTracking()
        // The TTS engine and this singleton's scope are shared app-wide; cancelling the
        // playback job stops speech without shutting either down
        playbackJob = null
        Log.d(TAG, "AudioTourService released")
    }

    // Private helper methods

    private fun startElapsedTimeTracking() {
        stopElapsedTimeTracking()
        elapsedTimeJob = serviceScope.launch {
            while (isActive) {
                delay(1000)
                val elapsed = ((System.currentTimeMillis() - startTimeMillis) / 1000).toInt()
                updateState { it.updateElapsedTime(elapsed) }
            }
        }
    }

    private fun stopElapsedTimeTracking() {
        elapsedTimeJob?.cancel()
        elapsedTimeJob = null
    }

    private fun markCurrentSessionAsPlayed() {
        updateState { state ->
            val sessions = state.sessions.toMutableList()
            val currentIndex = state.currentSessionIndex

            if (currentIndex in sessions.indices) {
                sessions[currentIndex] = sessions[currentIndex].markAsPlayed()
            }

            state.copy(sessions = sessions)
        }
    }

    private fun updateState(update: (AudioTourState) -> AudioTourState) {
        _tourState.value = update(_tourState.value)
    }
}
