# API Updates - Yelp & Weather

## Changes Summary

The data layer has been updated to reflect current API availability and pricing:

### 1. Yelp API - Removed from Free Tier

**Status:** ❌ No longer free

**Previous:** 500 requests/day free tier
**Current:** Minimum $300/month for 2,500 API calls

**Changes Made:**
- Removed Yelp from primary fallback chain
- Kept Yelp API interface for users who want to provide their own API key
- Updated POIRepository fallback: Wikipedia → Google Places
- Removed `YELP_API_KEY` constant from POIRepository
- Added note: "Users can provide their own Yelp API key via PreferencesManager"

**Updated Fallback Chain:**
```kotlin
// Before (when Yelp was free):
Wikipedia (free) → Yelp (free) → Google Places (paid)

// After (current):
Wikipedia (free) → Google Places (paid)
```

**Optional Yelp Usage:**
Users who have a paid Yelp account can still use it by providing their API key in settings. The `YelpApi` interface is retained for this purpose.

### 2. Weather API - Switched to Open-Meteo

**Status:** ✅ Free forever, no API key required

**Previous:** OpenWeatherMap (free tier: 1,000 calls/day, requires API key)
**Current:** Open-Meteo (free tier: 10,000 calls/day, no API key needed)

**Benefits:**
- No API key required
- Higher rate limits (10,000 vs 1,000)
- Commercial use allowed
- Open-source
- Better data quality (NOAA, DWD sources)

**Changes Made:**
- Replaced `OpenWeatherMapApi.kt` with `OpenMeteoApi.kt`
- Created `OpenMeteoDtos.kt` with WMO weather code mappings
- Updated `NetworkModule` to use `https://api.open-meteo.com/`
- Removed weather API key from `PreferencesManager`
- Removed `setWeatherApiKey()` method

## Current API Configuration

### Free APIs (No Key Required)

1. **Wikipedia** ✅
   - Geosearch and page content
   - Completely free
   - No rate limits (reasonable use)
   - Base URL: `https://en.wikipedia.org/`

2. **Open-Meteo** ✅
   - Weather and forecasts
   - Completely free
   - 10,000 requests/day
   - Base URL: `https://api.open-meteo.com/`

### APIs Requiring Keys

3. **News API** 🔑
   - News articles
   - Free tier: 100 requests/day
   - Requires API key
   - Get key: https://newsapi.org
   - **Configure in:** `gradle.properties`

4. **Google Places** 🔑
   - Places search (primary fallback)
   - Paid (but we have a key)
   - Already configured: `AIzaSyAC7c88eibag7ulCAc4z1n1OZ5AJYiS_aM`
   - Base URL: `https://maps.googleapis.com/`

### Optional APIs (User-Provided Keys)

5. **Yelp** 🔑 (Optional)
   - Business search
   - Requires paid plan ($300/month minimum)
   - Users can provide their own key in settings
   - Base URL: `https://api.yelp.com/`

## Cost Analysis

### Before Changes (with paid Yelp)
```
Wikipedia:        $0/month
Yelp:          $300/month (minimum)
OpenWeatherMap:   $0/month (free tier, but limited)
News API:         $0/month (free tier)
Google Places:   ~$50/month (moderate usage)
────────────────────────
Total:         $350/month
```

### After Changes (no Yelp, Open-Meteo)
```
Wikipedia:        $0/month
Open-Meteo:       $0/month
News API:         $0/month (free tier)
Google Places:   ~$50/month (moderate usage)
────────────────────────
Total:          $50/month
```

**Savings:** $300/month (86% reduction)

### With Aggressive Caching
```
Wikipedia:        $0/month
Open-Meteo:       $0/month
News API:         $0/month
Google Places:    ~$5/month (cached)
────────────────────────
Total:           $5/month
```

**Savings:** $345/month (98% reduction)

## Updated gradle.properties

```properties
# API Keys
GOOGLE_PLACES_API_KEY=AIzaSyAC7c88eibag7ulCAc4z1n1OZ5AJYiS_aM
NEWS_API_KEY=YOUR_NEWS_API_KEY_HERE

# Optional: Only if users have paid Yelp accounts
# YELP_API_KEY=YOUR_YELP_API_KEY_HERE
```

## Files Modified

1. **data/src/main/java/com/airoadtrip/data/api/**
   - ✅ Created: `OpenMeteoApi.kt`
   - ❌ Removed reference: `OpenWeatherMapApi.kt` (can be deleted)
   - ✅ Retained: `YelpApi.kt` (for optional user use)

2. **data/src/main/java/com/airoadtrip/data/api/dto/**
   - ✅ Created: `OpenMeteoDtos.kt`
   - ❌ Old: `OpenWeatherMapDtos.kt` (can be deleted)

3. **data/src/main/java/com/airoadtrip/data/di/NetworkModule.kt**
   - Changed weather base URL to Open-Meteo
   - Updated provider method to return `OpenMeteoApi`

4. **data/src/main/java/com/airoadtrip/data/repository/POIRepository.kt**
   - Removed `weatherApi` constructor parameter
   - Simplified fallback chain (Wikipedia → Google Places)
   - Removed `YELP_API_KEY` constant
   - Retained `fetchFromYelp()` method for optional use

5. **data/src/main/java/com/airoadtrip/data/preferences/PreferencesManager.kt**
   - Removed `weatherApiKey` from `UserPreferences`
   - Removed `setWeatherApiKey()` method
   - Removed `WEATHER_API_KEY` preference key
   - Retained `yelpApiKey` for optional user configuration

## POI Data Source Priority

### Primary Sources (Free)

1. **Wikipedia** - Free, rich content
   - Best for: Landmarks, attractions, historical sites
   - Coverage: Global
   - Data quality: High (community-curated)

2. **Google Places** - Paid, most reliable
   - Best for: Everything (restaurants, hotels, services)
   - Coverage: Comprehensive global coverage
   - Data quality: Very high (verified by Google)

### Optional Sources (User-Provided Keys)

3. **Yelp** - Paid ($300/month minimum)
   - Best for: Restaurants, cafes, local businesses
   - Coverage: Strong in North America, growing elsewhere
   - Data quality: High (reviews and ratings)
   - **Note:** Only available if user provides their own API key

## Weather Data

### Open-Meteo Features

**Current Weather:**
- Temperature (°F/°C)
- Feels like temperature
- Weather description (Clear, Cloudy, Rain, etc.)
- Wind speed (mph/kmh)
- Humidity percentage
- Weather codes (WMO standard)

**Forecast:**
- Hourly forecast (up to 16 days)
- Daily forecast
- Historical data (80+ years)

**No Configuration Needed:**
- No API key
- No registration
- No payment
- Just call the API

## Migration Checklist

✅ Switched from OpenWeatherMap to Open-Meteo
✅ Removed weather API key from preferences
✅ Updated network module with correct base URLs
✅ Simplified POI fallback chain
✅ Retained Yelp for optional user use
✅ Created comprehensive documentation

## Next Steps

1. **Delete deprecated files:**
   ```bash
   rm data/src/main/java/com/airoadtrip/data/api/OpenWeatherMapApi.kt
   rm data/src/main/java/com/airoadtrip/data/api/dto/OpenWeatherMapDtos.kt
   ```

2. **Create WeatherRepository:**
   - Inject `OpenMeteoApi`
   - Implement caching (1-hour expiration)
   - Map WMO codes to weather descriptions

3. **Update UI:**
   - Remove weather API key input field
   - Make Yelp API key optional in settings
   - Add note: "Yelp requires paid account"

4. **Test API calls:**
   - Verify Open-Meteo works without API key
   - Verify Wikipedia geosearch
   - Verify Google Places fallback

## Resources

- **Open-Meteo Docs:** https://open-meteo.com/en/docs
- **Wikipedia API:** https://www.mediawiki.org/wiki/API:Main_page
- **Google Places API:** https://developers.google.com/maps/documentation/places
- **News API:** https://newsapi.org/docs
- **Yelp Fusion API:** https://docs.developer.yelp.com (paid only)
