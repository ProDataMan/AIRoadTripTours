package com.airoadtrip.data.api.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Open-Meteo API response DTO.
 * Free weather API - no API key required.
 */
@JsonClass(generateAdapter = true)
data class OpenMeteoResponse(
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double,
    @Json(name = "elevation") val elevation: Double? = null,
    @Json(name = "timezone") val timezone: String? = null,
    @Json(name = "current") val current: OpenMeteoCurrent? = null,
    @Json(name = "hourly") val hourly: OpenMeteoHourly? = null
)

/**
 * Current weather data from Open-Meteo.
 */
@JsonClass(generateAdapter = true)
data class OpenMeteoCurrent(
    @Json(name = "time") val time: String,
    @Json(name = "temperature_2m") val temperature: Double,
    @Json(name = "apparent_temperature") val apparentTemperature: Double? = null,
    @Json(name = "relativehumidity_2m") val humidity: Int? = null,
    @Json(name = "weathercode") val weatherCode: Int,
    @Json(name = "windspeed_10m") val windSpeed: Double? = null
) {
    /**
     * Convert WMO weather code to description.
     * WMO codes: https://open-meteo.com/en/docs
     */
    fun weatherDescription(): String {
        return when (weatherCode) {
            0 -> "Clear sky"
            1 -> "Mainly clear"
            2 -> "Partly cloudy"
            3 -> "Overcast"
            45, 48 -> "Fog"
            51, 53, 55 -> "Drizzle"
            61, 63, 65 -> "Rain"
            71, 73, 75 -> "Snow"
            77 -> "Snow grains"
            80, 81, 82 -> "Rain showers"
            85, 86 -> "Snow showers"
            95 -> "Thunderstorm"
            96, 99 -> "Thunderstorm with hail"
            else -> "Unknown"
        }
    }

    /**
     * Returns emoji representing weather condition.
     */
    fun emoji(): String {
        return when (weatherCode) {
            0 -> "☀️"
            1, 2 -> "🌤️"
            3 -> "☁️"
            45, 48 -> "🌫️"
            51, 53, 55, 61, 63, 65, 80, 81, 82 -> "🌧️"
            71, 73, 75, 77, 85, 86 -> "❄️"
            95, 96, 99 -> "⛈️"
            else -> "🌤️"
        }
    }
}

/**
 * Hourly forecast data from Open-Meteo.
 */
@JsonClass(generateAdapter = true)
data class OpenMeteoHourly(
    @Json(name = "time") val time: List<String>,
    @Json(name = "temperature_2m") val temperature: List<Double>? = null,
    @Json(name = "weathercode") val weatherCode: List<Int>? = null,
    @Json(name = "windspeed_10m") val windSpeed: List<Double>? = null
)
