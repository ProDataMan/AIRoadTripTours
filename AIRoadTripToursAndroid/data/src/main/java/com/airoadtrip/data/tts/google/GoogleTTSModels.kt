package com.airoadtrip.data.tts.google

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Google Cloud Text-to-Speech API request/response models.
 */

@JsonClass(generateAdapter = true)
data class GoogleTTSRequest(
    @Json(name = "input") val input: GoogleTTSInput,
    @Json(name = "voice") val voice: GoogleTTSVoiceSelection,
    @Json(name = "audioConfig") val audioConfig: GoogleTTSAudioConfig
)

@JsonClass(generateAdapter = true)
data class GoogleTTSInput(
    @Json(name = "text") val text: String? = null,
    @Json(name = "ssml") val ssml: String? = null
)

@JsonClass(generateAdapter = true)
data class GoogleTTSVoiceSelection(
    @Json(name = "languageCode") val languageCode: String,
    @Json(name = "name") val name: String? = null,
    @Json(name = "ssmlGender") val ssmlGender: String? = null
)

@JsonClass(generateAdapter = true)
data class GoogleTTSAudioConfig(
    @Json(name = "audioEncoding") val audioEncoding: String,
    @Json(name = "speakingRate") val speakingRate: Double? = null,
    @Json(name = "pitch") val pitch: Double? = null,
    @Json(name = "volumeGainDb") val volumeGainDb: Double? = null,
    @Json(name = "sampleRateHertz") val sampleRateHertz: Int? = null
)

@JsonClass(generateAdapter = true)
data class GoogleTTSResponse(
    @Json(name = "audioContent") val audioContent: String
)

/**
 * List voices request/response models.
 */
@JsonClass(generateAdapter = true)
data class GoogleTTSListVoicesResponse(
    @Json(name = "voices") val voices: List<GoogleTTSVoiceInfo>
)

@JsonClass(generateAdapter = true)
data class GoogleTTSVoiceInfo(
    @Json(name = "languageCodes") val languageCodes: List<String>,
    @Json(name = "name") val name: String,
    @Json(name = "ssmlGender") val ssmlGender: String,
    @Json(name = "naturalSampleRateHertz") val naturalSampleRateHertz: Int
)

/**
 * Audio encoding formats.
 */
object GoogleTTSAudioEncoding {
    const val LINEAR16 = "LINEAR16"
    const val MP3 = "MP3"
    const val OGG_OPUS = "OGG_OPUS"
}

/**
 * Voice gender options.
 */
object GoogleTTSGender {
    const val MALE = "MALE"
    const val FEMALE = "FEMALE"
    const val NEUTRAL = "NEUTRAL"
}
