package com.airoadtrip.data.api

import com.airoadtrip.data.api.dto.OpenWeatherMapResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * OpenWeatherMap API service interface.
 * Documentation: https://openweathermap.org/api
 */
interface OpenWeatherMapApi {

    /**
     * Get current weather data by coordinates.
     *
     * @param latitude Latitude coordinate
     * @param longitude Longitude coordinate
     * @param apiKey API key
     * @param units Units of measurement (standard, metric, imperial)
     */
    @GET("data/2.5/weather")
    suspend fun getCurrentWeather(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double,
        @Query("appid") apiKey: String,
        @Query("units") units: String = "imperial" // Fahrenheit
    ): OpenWeatherMapResponse
}
