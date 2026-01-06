package com.airoadtrip.core.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Weather data model from OpenWeatherMap API.
 */
@JsonClass(generateAdapter = true)
data class WeatherData(
    @Json(name = "temperature") val temperature: Double, // Fahrenheit
    @Json(name = "feelsLike") val feelsLike: Double, // Fahrenheit
    @Json(name = "description") val description: String,
    @Json(name = "humidity") val humidity: Int, // percentage
    @Json(name = "windSpeed") val windSpeed: Double, // mph
    @Json(name = "iconCode") val iconCode: String? = null,
    @Json(name = "location") val location: Location,
    @Json(name = "timestamp") val timestamp: Long = System.currentTimeMillis()
) {
    /**
     * Returns formatted temperature string.
     */
    fun formattedTemperature(unit: TemperatureUnit = TemperatureUnit.FAHRENHEIT): String {
        val temp = when (unit) {
            TemperatureUnit.FAHRENHEIT -> temperature
            TemperatureUnit.CELSIUS -> (temperature - 32) * 5 / 9
        }
        return "%.0f°%s".format(temp, unit.symbol())
    }

    /**
     * Returns formatted wind speed.
     */
    fun formattedWindSpeed(): String {
        return "%.0f mph".format(windSpeed)
    }

    /**
     * Returns human-readable weather summary.
     */
    fun summary(): String {
        return "$description, ${formattedTemperature()}"
    }

    /**
     * Returns whether the data is stale (older than 1 hour).
     */
    fun isStale(): Boolean {
        val oneHourMillis = 60 * 60 * 1000
        return System.currentTimeMillis() - timestamp > oneHourMillis
    }

    /**
     * Returns emoji representing weather condition.
     */
    fun emoji(): String {
        return when {
            description.contains("clear", ignoreCase = true) -> "☀️"
            description.contains("cloud", ignoreCase = true) -> "☁️"
            description.contains("rain", ignoreCase = true) -> "🌧️"
            description.contains("snow", ignoreCase = true) -> "❄️"
            description.contains("thunder", ignoreCase = true) -> "⛈️"
            description.contains("fog", ignoreCase = true) -> "🌫️"
            else -> "🌤️"
        }
    }
}

/**
 * Temperature unit preference.
 */
enum class TemperatureUnit {
    FAHRENHEIT,
    CELSIUS;

    fun symbol(): String {
        return when (this) {
            FAHRENHEIT -> "F"
            CELSIUS -> "C"
        }
    }
}

/**
 * Weather forecast model.
 */
@JsonClass(generateAdapter = true)
data class WeatherForecast(
    @Json(name = "forecasts") val forecasts: List<WeatherData>,
    @Json(name = "location") val location: Location,
    @Json(name = "fetchedAt") val fetchedAt: Long = System.currentTimeMillis()
) {
    /**
     * Returns forecast for a specific day offset (0 = today, 1 = tomorrow, etc.).
     */
    fun forecastForDay(dayOffset: Int): WeatherData? {
        if (forecasts.isEmpty()) return null

        val targetTime = fetchedAt + (dayOffset * 24 * 60 * 60 * 1000)
        return forecasts.minByOrNull { Math.abs(it.timestamp - targetTime) }
    }

    /**
     * Returns highest temperature in forecast.
     */
    fun maxTemperature(): Double? = forecasts.maxOfOrNull { it.temperature }

    /**
     * Returns lowest temperature in forecast.
     */
    fun minTemperature(): Double? = forecasts.minOfOrNull { it.temperature }
}
