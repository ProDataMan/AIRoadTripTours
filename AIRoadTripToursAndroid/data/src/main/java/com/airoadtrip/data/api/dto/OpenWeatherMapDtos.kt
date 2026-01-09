package com.airoadtrip.data.api.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * OpenWeatherMap current weather response DTO.
 */
@JsonClass(generateAdapter = true)
data class OpenWeatherMapResponse(
    @Json(name = "coord") val coord: OpenWeatherCoord? = null,
    @Json(name = "weather") val weather: List<OpenWeatherCondition>? = null,
    @Json(name = "main") val main: OpenWeatherMain? = null,
    @Json(name = "wind") val wind: OpenWeatherWind? = null,
    @Json(name = "clouds") val clouds: OpenWeatherClouds? = null,
    @Json(name = "dt") val dt: Long? = null,
    @Json(name = "name") val name: String? = null
)

/**
 * OpenWeatherMap coordinates DTO.
 */
@JsonClass(generateAdapter = true)
data class OpenWeatherCoord(
    @Json(name = "lat") val lat: Double,
    @Json(name = "lon") val lon: Double
)

/**
 * OpenWeatherMap weather condition DTO.
 */
@JsonClass(generateAdapter = true)
data class OpenWeatherCondition(
    @Json(name = "id") val id: Int,
    @Json(name = "main") val main: String,
    @Json(name = "description") val description: String,
    @Json(name = "icon") val icon: String
)

/**
 * OpenWeatherMap main weather data DTO.
 */
@JsonClass(generateAdapter = true)
data class OpenWeatherMain(
    @Json(name = "temp") val temp: Double,
    @Json(name = "feels_like") val feelsLike: Double,
    @Json(name = "temp_min") val tempMin: Double,
    @Json(name = "temp_max") val tempMax: Double,
    @Json(name = "pressure") val pressure: Int,
    @Json(name = "humidity") val humidity: Int
)

/**
 * OpenWeatherMap wind data DTO.
 */
@JsonClass(generateAdapter = true)
data class OpenWeatherWind(
    @Json(name = "speed") val speed: Double,
    @Json(name = "deg") val deg: Int? = null,
    @Json(name = "gust") val gust: Double? = null
)

/**
 * OpenWeatherMap clouds data DTO.
 */
@JsonClass(generateAdapter = true)
data class OpenWeatherClouds(
    @Json(name = "all") val all: Int // cloudiness percentage
)
