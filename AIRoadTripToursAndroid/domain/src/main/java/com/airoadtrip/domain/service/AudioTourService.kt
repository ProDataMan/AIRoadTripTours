package com.airoadtrip.domain.service

import com.airoadtrip.domain.model.AudioNarrationSession
import com.airoadtrip.domain.model.AudioTourState
import com.airoadtrip.domain.model.PlaybackState
import kotlinx.coroutines.flow.StateFlow

/**
 * Service interface for managing audio tour playback.
 * Handles TTS synthesis, audio playback, and tour state management.
 */
interface AudioTourService {

    /**
     * Current state of the audio tour.
     */
    val tourState: StateFlow<AudioTourState>

    /**
     * Prepares an audio tour with the given narration sessions.
     *
     * @param sessions List of narration sessions for the tour
     * @param enableLocationTriggers Whether to enable location-based automatic playback
     * @return True if preparation was successful
     */
    suspend fun prepareTour(
        sessions: List<AudioNarrationSession>,
        enableLocationTriggers: Boolean = false
    ): Boolean

    /**
     * Starts playing the current narration session.
     * If tour is not started, begins from the first session.
     */
    suspend fun play()

    /**
     * Pauses the current narration playback.
     */
    suspend fun pause()

    /**
     * Resumes playback from where it was paused.
     */
    suspend fun resume()

    /**
     * Stops the current tour and clears all state.
     */
    suspend fun stop()

    /**
     * Skips to the next narration session.
     * @return True if there was a next session to skip to
     */
    suspend fun skipToNext(): Boolean

    /**
     * Goes back to the previous narration session.
     * @return True if there was a previous session to go back to
     */
    suspend fun skipToPrevious(): Boolean

    /**
     * Jumps to a specific session index.
     *
     * @param index Session index to jump to
     * @return True if the index was valid and jump was successful
     */
    suspend fun jumpToSession(index: Int): Boolean

    /**
     * Sets the playback speed multiplier.
     *
     * @param speed Speed multiplier (e.g., 1.0 = normal, 1.5 = 1.5x speed, 0.5 = half speed)
     */
    suspend fun setPlaybackSpeed(speed: Float)

    /**
     * Gets the current playback position in seconds.
     */
    fun getCurrentPosition(): Int

    /**
     * Gets the duration of the current session in seconds.
     */
    fun getCurrentSessionDuration(): Int

    /**
     * Checks if audio is currently playing.
     */
    fun isPlaying(): Boolean

    /**
     * Checks if tour is prepared and ready.
     */
    fun isPrepared(): Boolean

    /**
     * Releases all resources and cleans up.
     * Call this when the service is no longer needed.
     */
    fun release()
}

/**
 * Service interface for Text-to-Speech synthesis.
 * Converts text to spoken audio.
 */
interface TextToSpeechService {

    /**
     * Initializes the TTS engine.
     *
     * @return True if initialization was successful
     */
    suspend fun initialize(): Boolean

    /**
     * Speaks the given text.
     *
     * @param text Text to speak
     * @param utteranceId Unique ID for this utterance (for tracking)
     * @return True if synthesis started successfully
     */
    suspend fun speak(text: String, utteranceId: String): Boolean

    /**
     * Speaks the given text and suspends until it finishes.
     *
     * Initializes the engine if needed. Returns false if speech failed or was
     * interrupted (by [stop] or by another utterance replacing it).
     */
    suspend fun speakAndAwait(text: String, utteranceId: String): Boolean

    /**
     * Stops current speech synthesis.
     */
    suspend fun stop()

    /**
     * Checks if TTS is currently speaking.
     *
     * @return True if speaking
     */
    fun isSpeaking(): Boolean

    /**
     * Sets the speech rate.
     *
     * @param rate Speech rate (1.0 = normal, <1.0 = slower, >1.0 = faster)
     */
    fun setSpeechRate(rate: Float)

    /**
     * Sets the pitch.
     *
     * @param pitch Pitch (1.0 = normal, <1.0 = lower, >1.0 = higher)
     */
    fun setPitch(pitch: Float)

    /**
     * Gets available language voices.
     *
     * @return List of available language codes
     */
    fun getAvailableLanguages(): List<String>

    /**
     * Sets the language for TTS.
     *
     * @param languageCode Language code (e.g., "en-US")
     * @return True if language was set successfully
     */
    fun setLanguage(languageCode: String): Boolean

    /**
     * Releases TTS resources.
     */
    fun release()
}
