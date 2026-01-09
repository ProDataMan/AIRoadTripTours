package com.airoadtrip.data.api

import com.airoadtrip.data.api.dto.OpenMeteoResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Open-Meteo API service interface.
 *
 * Free weather API with no API key required.
 * Documentation: https://open-meteo.com/en/docs
 *
 * Features:
 * - No API key needed
 * - 10,000 requests/day free
 * - Current weather and forecasts
 * - Open-source and commercial use allowed
 */
interface OpenMeteoApi {

    /**
     * Get current weather and forecast data.
     *
     * @param latitude Latitude coordinate
     * @param longitude Longitude coordinate
     * @param current Current weather parameters (comma-separated)
     * @param temperatureUnit Temperature unit (fahrenheit or celsius)
     * @param windspeedUnit Wind speed unit (mph or kmh)
     * @param timezone Timezone for time values (default: auto)
     */
    @GET("v1/forecast")
    suspend fun getCurrentWeather(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,weathercode,windspeed_10m,relativehumidity_2m,apparent_temperature",
        @Query("temperature_unit") temperatureUnit: String = "fahrenheit",
        @Query("windspeed_unit") windspeedUnit: String = "mph",
        @Query("timezone") timezone: String = "auto"
    ): OpenMeteoResponse

    /**
     * Get weather forecast with hourly data.
     *
     * @param latitude Latitude coordinate
     * @param longitude Longitude coordinate
     * @param hourly Hourly parameters (comma-separated)
     * @param forecastDays Number of forecast days (1-16)
     * @param temperatureUnit Temperature unit (fahrenheit or celsius)
     * @param windspeedUnit Wind speed unit (mph or kmh)
     */
    @GET("v1/forecast")
    suspend fun getHourlyForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("hourly") hourly: String = "temperature_2m,weathercode,windspeed_10m",
        @Query("forecast_days") forecastDays: Int = 3,
        @Query("temperature_unit") temperatureUnit: String = "fahrenheit",
        @Query("windspeed_unit") windspeedUnit: String = "mph"
    ): OpenMeteoResponse
}
