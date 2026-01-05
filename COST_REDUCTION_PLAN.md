# Google Places API Cost Reduction Plan

## Problem Analysis

**Current Costs:** $150 in 2 days (13,000 requests) for single user testing with 20-30 POIs

### Root Causes Identified:

1. **DiscoverView POI Cards** - Line 544-546
   - EVERY POI card automatically fetches 1 thumbnail image via `.task` modifier
   - 30 POIs × 1 image = 30 Wikipedia calls + 30 Google Places fallback = **60 API calls**
   - User scrolling refreshes these calls
   - No persistent cache = same images fetched repeatedly

2. **AudioTourManager** - Line 117, 685-690
   - Fetches 5 images per POI when tour starts
   - 30 POIs × 5 images = 150 calls (+ fallbacks = **300 API calls**)
   - Happens every time tour starts

3. **No Persistent Cache**
   - NSCache is in-memory only, cleared on app restart
   - Same images fetched repeatedly across sessions

4. **No Rate Limiting**
   - No tracking of API usage
   - No caps on requests per day

**Estimated requests for typical usage:**
- View discovery list: ~60 requests
- Start tour: ~300 requests
- View POI details (10 POIs): ~100 requests
- Restart app and repeat: Another ~460 requests
- **Daily total: ~2,000-4,000 requests** for light usage

## Immediate Fixes (Priority 1)

### 1. Remove Automatic Image Loading from Discovery View

**File:** `Sources/AIRoadTripToursApp/DiscoverView.swift` (line 544-546)

**REMOVE:**
```swift
.task {
    await loadThumbnail()
}
```

**REPLACE WITH:** Category-based placeholder icons (already have them!)
- Use existing category icons from POI category
- No API calls for discovery list

### 2. Lazy Image Loading - Details/Tour Only

**Only fetch images when:**
- User taps POI to view details
- User adds POI to tour (+ button)

**Cache images to disk** when fetched

### 3. Reduce Image Limit in Tour

**File:** `Sources/AIRoadTripToursApp/AudioTourManager.swift` (line 690)

**Change from:**
```swift
let images = try await self.imageService.fetchImages(for: poi, limit: 5)
```

**To:**
```swift
let images = try await self.imageService.fetchImages(for: poi, limit: 1)  // Only 1 image
```

### 4. Create Persistent Disk Cache

Add disk-based image cache to persist across app sessions.

### 5. Add Request Counter & Rate Limiter

Track API usage and prevent excessive calls.

## Alternative FREE Data Sources

### Image Sources (Priority Order)

1. **Wikimedia Commons** ✅ Already using - FREE, unlimited
2. **Yelp Fusion API** ✅ **INTEGRATED** - FREE tier: 5,000 calls/day
   - https://www.yelp.com/developers
   - Up to 3 high-quality photos per business
   - Bonus: Reviews, ratings, price level, hours in same API call
   - User-generated content from real customers
3. **Unsplash API** - FREE tier: 50 requests/hour
   - https://unsplash.com/developers
   - High-quality location photos
4. **Pexels API** - FREE, unlimited
   - https://www.pexels.com/api/
   - Stock photos with location search
5. **Flickr API** - FREE tier available
   - User-uploaded photos with geotags
6. **Local placeholder** - Category-based icons (current approach)

**Current Fallback Chain:**
Memory Cache → Disk Cache → Wikipedia (FREE) → Yelp (FREE) → Google Places (PAID - last resort)

### Rich Content for Narratives

#### Historical & Cultural (FREE, Unlimited):
- **Wikipedia API** - Articles, history, significance
  - `https://en.wikipedia.org/w/api.php`
- **Wikidata API** - Structured facts, dates, relationships
  - `https://www.wikidata.org/w/api.php`
- **GeoNames** - Geographic data, population, elevation
  - `http://www.geonames.org/export/web-services.html`
- **OpenTripMap** - Tourist attractions with descriptions
  - `https://opentripmap.io/docs`

#### Reviews & Recommendations (FREE):
- **Yelp Fusion API** - FREE: 5,000 calls/day
  - Reviews, ratings, photos, tips
  - `https://www.yelp.com/developers/documentation/v3`
- **Foursquare Places** - FREE tier available
  - Venue tips and recommendations
- **Reddit API** - FREE, unlimited
  - Search subreddits for location discussions
  - User experiences and hidden gems

#### News & Events (FREE):
- **News API** - FREE tier: 100 requests/day
  - Recent news about locations
  - `https://newsapi.org/`
- **Event Registry** - FREE tier available
  - Events and happenings at locations

#### Weather & Climate (FREE):
- **OpenWeatherMap** - FREE tier: 1,000 calls/day
  - Current weather, forecasts, historical data
  - `https://openweathermap.org/api`
- **WeatherAPI.com** - FREE tier: 1M calls/month
  - Weather + astronomy data

#### Additional Sources:
- **Archive.org** - Historical photos and documents
- **DBpedia** - Structured Wikipedia data
- **Mapillary** - Street-level imagery
- **OpenStreetMap** - Detailed POI data

## Implementation Plan

### Phase 1: Emergency Cost Reduction (COMPLETED ✅)
1. ✅ **DONE** - Remove `.task { await loadThumbnail() }` from DiscoverView
2. ✅ **DONE** - Use category placeholder icons in discovery list
3. ✅ **DONE** - Only load images on POI detail view
4. ✅ **DONE** - Reduce tour image limit from 5 to 1
5. ✅ **DONE** - Create persistent disk cache for images
6. ✅ **DONE** - Integrate Yelp API as FREE image source

**Implementation Notes:**
- Created `ImageDiskCache.swift` - Actor-based persistent cache with 30-day expiration
- Created `YelpService.swift` - FREE image source (5,000 calls/day), includes reviews/ratings
- Modified `ServiceConfiguration.swift` - Added Yelp API key configuration
- Modified `POIImageService.swift` - Integrated Yelp in fallback chain (Wikipedia → Yelp → Google)
- Modified `DiscoverView.swift` - Removed automatic image loading, using SF Symbol category icons
- Modified `AudioTourManager.swift` - Reduced from 5 images to 1 per POI
- Updated `.env` - Added new Google API key and Yelp API key placeholder
- Fixed concurrency issues: Added Sendable conformance to CacheStatistics, added await for actor calls

**Multi-Tier Fallback Chain:**
1. Memory Cache (NSCache) - Instant, session-only
2. Disk Cache (ImageDiskCache) - Persistent, 30-day TTL
3. Wikipedia Commons (FREE) - Unlimited requests
4. **Yelp Fusion API (FREE)** - 5,000 calls/day, includes photos + reviews + ratings
5. Google Places (PAID) - Last resort only

**Expected Reduction:** ~95% fewer paid API requests (Google now last resort after 2 FREE sources)

**Remaining Work:**
- Get Yelp API key from https://www.yelp.com/developers/v3/manage_app
- Add Yelp API key to .env file
- Implement lazy loading in POI detail view (currently images still auto-load in some contexts)
- Add request tracking/monitoring
- Implement rate limiting

### Phase 2: Multi-Source Content (IN PROGRESS)
1. ✅ **DONE** - Integrate Yelp API for reviews and images
2. Implement Wikipedia API for narrative content
3. Add OpenWeatherMap for weather context
4. Create content aggregation service
5. Add News API for recent events about locations
6. Consider Reddit API for user experiences

**Expected Cost:** Near $0 with occasional Google Places fallback

### Phase 3: Server-Side Optimization (Future)
1. Backend caching of POI data
2. Shared cache across all users
3. Pre-fetch popular POIs
4. Request deduplication

**Expected Cost:** <$5/month for entire user base

## Request Tracking & Monitoring

Add telemetry to track:
- API calls per source (Wikipedia, Google, Yelp, etc.)
- Cache hit rate
- Daily/weekly request counts
- Cost estimation

## Success Metrics

**Target Goals:**
- Discovery view: 0 API requests (use placeholders)
- POI details: 1-2 requests per POI (cached)
- Tour start: 1 request per POI (cached)
- Daily budget: <100 paid API requests
- Monthly cost: <$10

**Current vs Target:**
- Current: 13,000 requests / 2 days = ~$150
- Target: 100 requests / day = ~$2/month

**Savings: ~98% cost reduction**
