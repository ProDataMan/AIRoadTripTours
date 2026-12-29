package com.airoadtrip.data.tts.google

import android.util.Base64
import com.airoadtrip.core.models.APIService
import com.airoadtrip.core.models.ApiUsageEvent
import com.airoadtrip.core.models.UsageOperation
import com.airoadtrip.core.utils.Result
import com.airoadtrip.data.usage.ApiPriceBook
import com.airoadtrip.domain.service.UsageTracker
import com.airoadtrip.domain.repository.TTSAudio
import com.airoadtrip.domain.repository.TTSException
import com.airoadtrip.domain.repository.TTSOptions
import com.airoadtrip.domain.repository.TTSService
import com.airoadtrip.domain.repository.TTSVoice
import com.airoadtrip.domain.repository.VoiceGender
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Google Cloud Text-to-Speech implementation of TTSService.
 *
 * Uses Google Cloud TTS API for high-quality speech synthesis with
 * WaveNet and Neural2 voices.
 */
@Singleton
class GoogleTTSService @Inject constructor(
    private val api: GoogleTTSApi,
    private val apiKey: String,
    private val usageTracker: UsageTracker
) : TTSService {

    override suspend fun textToSpeech(
        text: String,
        voice: String?,
        options: TTSOptions
    ): Result<TTSAudio> {
        return try {
            val request = GoogleTTSRequest(
                input = GoogleTTSInput(text = text),
                voice = GoogleTTSVoiceSelection(
                    languageCode = "en-US",
                    name = voice ?: DEFAULT_VOICE,
                    ssmlGender = GoogleTTSGender.NEUTRAL
                ),
                audioConfig = GoogleTTSAudioConfig(
                    audioEncoding = mapAudioFormat(options.format),
                    speakingRate = options.speed,
                    pitch = options.pitch,
                    volumeGainDb = options.volumeGainDb,
                    sampleRateHertz = options.sampleRate
                )
            )

            val voiceName = voice ?: DEFAULT_VOICE
            val response = try {
                api.synthesize(request, apiKey)
            } catch (e: Exception) {
                usageTracker.record(
                    ApiUsageEvent(
                        service = APIService.TEXT_TO_SPEECH,
                        operation = UsageOperation.TTS_GOOGLE,
                        characters = text.length,
                        success = false,
                        detail = e.message?.take(200)
                    )
                )
                throw e
            }

            // Billed per input character, at a rate that depends on the voice tier
            usageTracker.record(
                ApiUsageEvent(
                    service = APIService.TEXT_TO_SPEECH,
                    operation = UsageOperation.TTS_GOOGLE,
                    costUsd = ApiPriceBook.googleTtsCost(text.length, voiceName),
                    characters = text.length,
                    model = voiceName
                )
            )

            // Decode base64 audio content
            val audioData = Base64.decode(response.audioContent, Base64.DEFAULT)

            val audio = TTSAudio(
                audioData = audioData,
                format = options.format,
                duration = estimateDuration(text.length, options.speed),
                characterCount = text.length
            )

            Result.success(audio)
        } catch (e: Exception) {
            Result.error(TTSException("Failed to synthesize speech: ${e.message}", e))
        }
    }

    override suspend fun getAvailableVoices(): Result<List<TTSVoice>> {
        return try {
            val response = api.listVoices(apiKey, "en-US")

            val voices = response.voices.map { voiceInfo ->
                TTSVoice(
                    id = voiceInfo.name,
                    name = voiceInfo.name,
                    language = voiceInfo.languageCodes.firstOrNull() ?: "en-US",
                    gender = mapGender(voiceInfo.ssmlGender),
                    description = "Sample rate: ${voiceInfo.naturalSampleRateHertz} Hz"
                )
            }

            Result.success(voices)
        } catch (e: Exception) {
            Result.error(TTSException("Failed to get voices: ${e.message}", e))
        }
    }

    override fun getProviderName(): String = "Google Cloud TTS"

    /**
     * Maps TTSOptions audio format to Google TTS encoding.
     */
    private fun mapAudioFormat(format: String): String {
        return when (format.lowercase()) {
            "mp3" -> GoogleTTSAudioEncoding.MP3
            "wav" -> GoogleTTSAudioEncoding.LINEAR16
            "ogg" -> GoogleTTSAudioEncoding.OGG_OPUS
            else -> GoogleTTSAudioEncoding.MP3
        }
    }

    /**
     * Maps Google TTS gender to VoiceGender enum.
     */
    private fun mapGender(ssmlGender: String): VoiceGender {
        return when (ssmlGender.uppercase()) {
            GoogleTTSGender.MALE -> VoiceGender.MALE
            GoogleTTSGender.FEMALE -> VoiceGender.FEMALE
            GoogleTTSGender.NEUTRAL -> VoiceGender.NEUTRAL
            else -> VoiceGender.NEUTRAL
        }
    }

    /**
     * Estimates audio duration based on text length and speaking rate.
     * Average speaking rate is ~150 words per minute.
     */
    private fun estimateDuration(characterCount: Int, speed: Double): Double {
        val wordsPerMinute = 150.0 * speed
        val charactersPerMinute = wordsPerMinute * 5.0 // Average word length
        val minutes = characterCount / charactersPerMinute
        return minutes * 60.0 // Convert to seconds
    }

    companion object {
        // Default to WaveNet voice for best quality
        private const val DEFAULT_VOICE = "en-US-Neural2-C"
    }
}
