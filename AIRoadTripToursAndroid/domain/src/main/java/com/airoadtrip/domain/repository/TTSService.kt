package com.airoadtrip.domain.repository

import com.airoadtrip.core.utils.Result
import java.io.File

/**
 * Text-to-Speech service interface.
 *
 * Provides abstraction over different TTS providers (Google Cloud TTS, OpenAI TTS, etc.)
 * allowing easy switching between providers without changing application code.
 */
interface TTSService {

    /**
     * Converts text to speech audio.
     *
     * @param text The text to convert to speech
     * @param voice Optional voice identifier (provider-specific)
     * @param options Additional TTS options
     * @return Result containing the audio file or error
     */
    suspend fun textToSpeech(
        text: String,
        voice: String? = null,
        options: TTSOptions = TTSOptions()
    ): Result<TTSAudio>

    /**
     * Gets available voices for this TTS provider.
     *
     * @return Result containing list of available voices or error
     */
    suspend fun getAvailableVoices(): Result<List<TTSVoice>>

    /**
     * Gets the provider name for logging/debugging.
     */
    fun getProviderName(): String
}

/**
 * TTS audio result containing the generated audio data.
 *
 * @property audioData Raw audio bytes (typically MP3, WAV, or OGG)
 * @property format Audio format (mp3, wav, ogg, etc.)
 * @property duration Estimated duration in seconds (if available)
 * @property characterCount Number of characters in original text
 */
data class TTSAudio(
    val audioData: ByteArray,
    val format: String,
    val duration: Double? = null,
    val characterCount: Int
) {
    /**
     * Saves audio to a file.
     *
     * @param file Destination file
     */
    fun saveToFile(file: File) {
        file.writeBytes(audioData)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as TTSAudio

        if (!audioData.contentEquals(other.audioData)) return false
        if (format != other.format) return false
        if (duration != other.duration) return false
        if (characterCount != other.characterCount) return false

        return true
    }

    override fun hashCode(): Int {
        var result = audioData.contentHashCode()
        result = 31 * result + format.hashCode()
        result = 31 * result + (duration?.hashCode() ?: 0)
        result = 31 * result + characterCount
        return result
    }
}

/**
 * Represents a TTS voice option.
 *
 * @property id Provider-specific voice identifier
 * @property name Human-readable voice name
 * @property language Language code (e.g., "en-US", "es-ES")
 * @property gender Voice gender (male, female, neutral)
 * @property description Additional voice description
 */
data class TTSVoice(
    val id: String,
    val name: String,
    val language: String,
    val gender: VoiceGender,
    val description: String? = null
)

/**
 * Voice gender options.
 */
enum class VoiceGender {
    MALE,
    FEMALE,
    NEUTRAL
}

/**
 * TTS generation options.
 *
 * @property speed Speech speed (0.25 to 4.0, 1.0 is normal)
 * @property pitch Voice pitch adjustment (-20.0 to 20.0, 0.0 is normal)
 * @property volumeGainDb Volume gain in decibels (-96.0 to 16.0)
 * @property sampleRate Audio sample rate in Hz (e.g., 24000, 48000)
 * @property format Preferred audio format (mp3, wav, ogg)
 */
data class TTSOptions(
    val speed: Double = 1.0,
    val pitch: Double = 0.0,
    val volumeGainDb: Double = 0.0,
    val sampleRate: Int? = null,
    val format: String = "mp3"
) {
    init {
        require(speed in 0.25..4.0) { "Speed must be between 0.25 and 4.0" }
        require(pitch in -20.0..20.0) { "Pitch must be between -20.0 and 20.0" }
        require(volumeGainDb in -96.0..16.0) { "Volume gain must be between -96.0 and 16.0 dB" }
    }
}

/**
 * Exception for TTS service errors.
 */
class TTSException(message: String, cause: Throwable? = null) : Exception(message, cause)
