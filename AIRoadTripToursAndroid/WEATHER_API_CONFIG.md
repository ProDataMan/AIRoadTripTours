# Weather API Configuration - Open-Meteo

## Overview

The Android app uses **Open-Meteo** for weather data - a completely free, no-API-key-required weather service.

## Why Open-Meteo?

| Feature | Open-Meteo | OpenWeatherMap |
|---------|------------|----------------|
| Cost | **FREE forever** | Free tier: 1,000 calls/day |
| API Key | **Not required** | Required |
| Rate Limit | 10,000 requests/day | 1,000 requests/day (free) |
| Data Quality | High (NOAA, DWD sources) | High |
| Forecast | Up to 16 days | Up to 5 days (free) |
| Commercial Use | ✅ Allowed | ❌ Requires paid plan |

## API Details

**Base URL:** `https://api.open-meteo.com/`

**Documentation:** https://open-meteo.com/en/docs

**License:** Open-source (CC BY 4.0), commercial use allowed

## Current Weather Endpoint

```
GET https://api.open-meteo.com/v1/forecast
```

### Required Parameters
- `latitude` - Latitude coordinate (e.g., 37.7749)
- `longitude` - Longitude coordinate (e.g., -122.4194)

### Optional Parameters
- `current` - Current weather variables (comma-separated)
  - `temperature_2m` - Temperature at 2 meters
  - `apparent_temperature` - Feels like temperature
  - `weathercode` - WMO weather code
  - `windspeed_10m` - Wind speed at 10 meters
  - `relativehumidity_2m` - Relative humidity
- `temperature_unit` - `fahrenheit` or `celsius` (default: celsius)
- `windspeed_unit` - `mph` or `kmh` (default: kmh)
- `timezone` - Timezone (default: auto)

### Example Request

```bash
curl "https://api.open-meteo.com/v1/forecast?latitude=37.7749&longitude=-122.4194&current=temperature_2m,weathercode,windspeed_10m,relativehumidity_2m,apparent_temperature&temperature_unit=fahrenheit&windspeed_unit=mph"
```

### Example Response

```json
{
  "latitude": 37.77,
  "longitude": -122.42,
  "elevation": 16.0,
  "timezone": "America/Los_Angeles",
  "current": {
    "time": "2024-01-06T12:00",
    "temperature_2m": 58.5,
    "apparent_temperature": 56.2,
    "weathercode": 3,
    "windspeed_10m": 12.4,
    "relativehumidity_2m": 65
  }
}
```

## Weather Codes (WMO Standard)

Open-Meteo uses WMO (World Meteorological Organization) weather codes:

| Code | Description | Icon |
|------|-------------|------|
| 0 | Clear sky | ☀️ |
| 1 | Mainly clear | 🌤️ |
| 2 | Partly cloudy | 🌤️ |
| 3 | Overcast | ☁️ |
| 45, 48 | Fog | 🌫️ |
| 51, 53, 55 | Drizzle | 🌧️ |
| 61, 63, 65 | Rain | 🌧️ |
| 71, 73, 75 | Snow | ❄️ |
| 77 | Snow grains | ❄️ |
| 80, 81, 82 | Rain showers | 🌧️ |
| 85, 86 | Snow showers | ❄️ |
| 95 | Thunderstorm | ⛈️ |
| 96, 99 | Thunderstorm with hail | ⛈️ |

## Android Implementation

### API Service

```kotlin
interface OpenMeteoApi {
    @GET("v1/forecast")
    suspend fun getCurrentWeather(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,weathercode,windspeed_10m,relativehumidity_2m,apparent_temperature",
        @Query("temperature_unit") temperatureUnit: String = "fahrenheit",
        @Query("windspeed_unit") windspeedUnit: String = "mph",
        @Query("timezone") timezone: String = "auto"
    ): OpenMeteoResponse
}
```

### Response DTOs

```kotlin
data class OpenMeteoResponse(
    val latitude: Double,
    val longitude: Double,
    val current: OpenMeteoCurrent?
)

data class OpenMeteoCurrent(
    val time: String,
    val temperature: Double,
    val apparentTemperature: Double?,
    val humidity: Int?,
    val weatherCode: Int,
    val windSpeed: Double?
) {
    fun weatherDescription(): String {
        return when (weatherCode) {
            0 -> "Clear sky"
            1 -> "Mainly clear"
            2 -> "Partly cloudy"
            3 -> "Overcast"
            // ... more mappings
        }
    }
}
```

### Network Module Configuration

```kotlin
@Provides
@Singleton
@Named("weather")
fun provideWeatherRetrofit(
    moshi: Moshi,
    okHttpClient: OkHttpClient
): Retrofit {
    return Retrofit.Builder()
        .baseUrl("https://api.open-meteo.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
}

@Provides
@Singleton
fun provideOpenMeteoApi(@Named("weather") retrofit: Retrofit): OpenMeteoApi {
    return retrofit.create(OpenMeteoApi::class.java)
}
```

## Usage in Repository

Create a `WeatherRepository` to fetch weather data:

```kotlin
class WeatherRepository @Inject constructor(
    private val openMeteoApi: OpenMeteoApi,
    private val memoryCache: MemoryCache
) {
    suspend fun getWeather(location: Location): Result<WeatherData> {
        val cacheKey = "weather:${location.latitude}:${location.longitude}"

        // Try cache first
        memoryCache.get<WeatherData>(cacheKey)?.let {
            if (!it.isStale()) {
                return Result.Success(it)
            }
        }

        // Fetch from API (no API key needed!)
        return try {
            val response = openMeteoApi.getCurrentWeather(
                latitude = location.latitude,
                longitude = location.longitude
            )

            val weatherData = response.current?.let {
                WeatherData(
                    temperature = it.temperature,
                    feelsLike = it.apparentTemperature ?: it.temperature,
                    description = it.weatherDescription(),
                    humidity = it.humidity ?: 0,
                    windSpeed = it.windSpeed ?: 0.0,
                    iconCode = it.weatherCode.toString(),
                    location = location,
                    timestamp = System.currentTimeMillis()
                )
            } ?: return Result.Error("No weather data")

            memoryCache.put(cacheKey, weatherData)
            Result.Success(weatherData)
        } catch (e: Exception) {
            Result.Error("Weather fetch failed: ${e.message}")
        }
    }
}
```

## Rate Limits & Caching

Even though Open-Meteo allows 10,000 requests/day, implement caching to minimize API calls:

**Cache Strategy:**
- Cache weather data for 1 hour (weather doesn't change that frequently)
- Store in memory cache for quick access
- No need to store in Room database (weather is time-sensitive)

**Check if data is stale:**
```kotlin
fun WeatherData.isStale(): Boolean {
    val oneHourMillis = 60 * 60 * 1000
    return System.currentTimeMillis() - timestamp > oneHourMillis
}
```

## Additional Features

### Hourly Forecast

```kotlin
@GET("v1/forecast")
suspend fun getHourlyForecast(
    @Query("latitude") latitude: Double,
    @Query("longitude") longitude: Double,
    @Query("hourly") hourly: String = "temperature_2m,weathercode,windspeed_10m",
    @Query("forecast_days") forecastDays: Int = 3,
    @Query("temperature_unit") temperatureUnit: String = "fahrenheit",
    @Query("windspeed_unit") windspeedUnit: String = "mph"
): OpenMeteoResponse
```

### Historical Weather

Open-Meteo also provides historical weather data (80+ years):

```
GET https://archive-api.open-meteo.com/v1/archive
```

## Configuration Summary

✅ **No API key required** - Just call the API directly
✅ **No registration needed** - Start using immediately
✅ **Free forever** - No paid tiers, completely free
✅ **High rate limits** - 10,000 requests/day
✅ **Commercial use** - Allowed without restrictions
✅ **Already configured** - OpenMeteoApi and DTOs implemented

## Changes Made

1. **Replaced OpenWeatherMap with Open-Meteo**
   - Removed `OpenWeatherMapApi.kt`
   - Created `OpenMeteoApi.kt`
   - Created `OpenMeteoDtos.kt`

2. **Updated NetworkModule**
   - Changed base URL to `https://api.open-meteo.com/`
   - Removed API key requirements

3. **Updated PreferencesManager**
   - Removed `weatherApiKey` from UserPreferences
   - Removed `setWeatherApiKey()` method
   - Removed `WEATHER_API_KEY` preference key

4. **Simplified Configuration**
   - No API key storage needed
   - No API key input UI needed
   - No API key validation needed

## Next Steps

To use weather data in your app:

1. Create `WeatherRepository` (similar to POIRepository)
2. Inject `OpenMeteoApi` via Hilt
3. Call `getCurrentWeather()` with latitude/longitude
4. Map `OpenMeteoCurrent` to your `WeatherData` model
5. Display weather in UI with emoji/icon

## Resources

- **Documentation:** https://open-meteo.com/en/docs
- **API Explorer:** https://open-meteo.com/en/docs (interactive playground)
- **GitHub:** https://github.com/open-meteo/open-meteo
- **License:** https://open-meteo.com/en/license
