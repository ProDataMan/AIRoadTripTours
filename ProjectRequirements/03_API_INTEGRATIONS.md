# API Integrations and Data Sources

## API Strategy

### Core Principle
Minimize costs by using FREE APIs first, with paid APIs as last resort only.

### Fallback Chain
1. Cache (memory/disk) - FREE, instant
2. Wikipedia - FREE, unlimited
3. Yelp - FREE, 5,000/day
4. OpenWeatherMap - FREE, 1,000/day
5. News API - FREE, 100/day
6. Google Places - PAID, last resort

## API Services

### 1. Yelp Fusion API

**Purpose**: Business photos, reviews, ratings, hours

**Endpoints Used**:
- `GET /v3/businesses/search` - Search for businesses by location
- `GET /v3/businesses/{id}` - Get business details with photos

**Cost**: FREE - 5,000 API calls per day

**Data Provided**:
- Up to 3 high-quality photos per business
- User reviews and ratings
- Price level ($, $$, $$$, $$$$)
- Hours of operation
- Phone number and website
- Categories

**Authentication**: Bearer token in Authorization header

**Rate Limits**: 5,000 calls per 24 hours

**Documentation**: https://www.yelp.com/developers/documentation/v3

**API Key Setup**:
1. Create account at https://www.yelp.com/developers
2. Create new app
3. Copy API key
4. Add to .env: `YELP_API_KEY=your_key_here`

**Implementation**:
- iOS: `YelpService.swift` (actor-based)
- Android: Planned (Kotlin coroutines)

**Example Request**:
```
GET https://api.yelp.com/v3/businesses/search?
  term=Golden%20Gate%20Bridge&
  latitude=37.8199&
  longitude=-122.4783&
  radius=100

Headers:
  Authorization: Bearer YOUR_API_KEY
```

**Example Response**:
```json
{
  "businesses": [{
    "id": "golden-gate-bridge-sf",
    "name": "Golden Gate Bridge",
    "rating": 4.5,
    "review_count": 2847,
    "photos": [
      "https://s3-media.yelp.com/photo1.jpg",
      "https://s3-media.yelp.com/photo2.jpg",
      "https://s3-media.yelp.com/photo3.jpg"
    ],
    "price": "$$",
    "location": {...},
    "phone": "+14155551234"
  }]
}
```

### 2. Wikipedia API

**Purpose**: Articles, historical context, summaries

**Endpoints Used**:
- `GET /w/api.php?action=query&list=search` - Search for articles
- `GET /w/api.php?action=query&prop=extracts` - Get article content
- `GET /w/api.php?action=query&prop=imageinfo` - Get images

**Cost**: FREE - Unlimited

**Data Provided**:
- Full article text
- Article summaries (first paragraph)
- Page URLs
- Historical facts with date patterns
- Images from Wikimedia Commons

**Authentication**: None required

**Rate Limits**: Please use User-Agent header identifying your app

**Documentation**: https://www.mediawiki.org/wiki/API:Main_page

**API Key Setup**: None needed - just set `WIKIPEDIA_API_ENABLED=true`

**Implementation**:
- iOS: `WikipediaService.swift`, `WikipediaEnrichmentService.swift`
- Android: Planned

**Example Request**:
```
GET https://en.wikipedia.org/w/api.php?
  action=query&
  format=json&
  list=search&
  srsearch=Golden%20Gate%20Bridge&
  srlimit=1

Headers:
  User-Agent: AIRoadTripTours/1.0
```

**Example Response**:
```json
{
  "query": {
    "search": [{
      "title": "Golden Gate Bridge",
      "pageid": 44407,
      "snippet": "The Golden Gate Bridge is a suspension bridge spanning..."
    }]
  }
}
```

### 3. OpenWeatherMap API

**Purpose**: Current weather, forecasts, climate data

**Endpoints Used**:
- `GET /data/2.5/weather` - Current weather
- `GET /data/2.5/forecast` - 5-day forecast (3-hour intervals)

**Cost**: FREE - 1,000 API calls per day

**Data Provided**:
- Current temperature (°F/°C)
- "Feels like" temperature
- Weather description
- Humidity percentage
- Wind speed
- Weather icon codes

**Authentication**: API key in query parameter

**Rate Limits**: 1,000 calls per day (60 calls per minute)

**Documentation**: https://openweathermap.org/api

**API Key Setup**:
1. Sign up at https://home.openweathermap.org/users/sign_up
2. Verify email
3. Go to "My API Keys"
4. Copy default key (or create new one)
5. Add to .env: `OPENWEATHERMAP_API_KEY=your_key_here`
6. Wait 10 min - 2 hours for activation

**Implementation**:
- iOS: `OpenWeatherMapService.swift`
- Android: Planned

**Example Request**:
```
GET https://api.openweathermap.org/data/2.5/weather?
  lat=37.8199&
  lon=-122.4783&
  appid=YOUR_API_KEY&
  units=imperial
```

**Example Response**:
```json
{
  "main": {
    "temp": 72.5,
    "feels_like": 75.0,
    "humidity": 65
  },
  "weather": [{
    "description": "Clear sky",
    "icon": "01d"
  }],
  "wind": {
    "speed": 12.5
  }
}
```

### 4. News API

**Purpose**: Recent news articles about locations

**Endpoints Used**:
- `GET /v2/everything` - Search all articles
- `GET /v2/top-headlines` - Get top headlines

**Cost**: FREE - 100 API calls per day (Developer tier)

**Data Provided**:
- Article title and description
- Publication date
- Source name
- Article URL
- Author
- Image URL

**Authentication**: API key in query parameter or header

**Rate Limits**: 100 requests per day (developer tier)

**Documentation**: https://newsapi.org/docs

**API Key Setup**:
1. Register at https://newsapi.org/register
2. Copy API key from dashboard
3. Add to .env: `NEWS_API_KEY=your_key_here`

**Note**: Developer tier cannot be used in production apps (fine for testing)

**Implementation**:
- iOS: `NewsService.swift`
- Android: Planned

**Example Request**:
```
GET https://newsapi.org/v2/everything?
  q=Golden%20Gate%20Bridge&
  from=2025-12-05&
  sortBy=relevancy&
  apiKey=YOUR_API_KEY
```

**Example Response**:
```json
{
  "articles": [{
    "source": {"name": "CNN"},
    "author": "John Doe",
    "title": "Golden Gate Bridge celebrates 88th anniversary",
    "description": "The iconic bridge marks another year...",
    "url": "https://example.com/article",
    "urlToImage": "https://example.com/image.jpg",
    "publishedAt": "2025-05-27T10:00:00Z"
  }]
}
```

### 5. Google Places API

**Purpose**: POI details, photos (last resort fallback only)

**Endpoints Used**:
- `GET /maps/api/place/textsearch/json` - Search for places
- `GET /maps/api/place/details/json` - Get place details
- `GET /maps/api/place/photo` - Get place photos

**Cost**: PAID - Pay per request

**Pricing** (as of 2025):
- Text Search: $32 per 1,000 requests
- Place Details: $17 per 1,000 requests
- Place Photos: $7 per 1,000 requests

**Monthly Free Credit**: $200 (covers ~40,000 Place Details requests)

**Data Provided**:
- Place name, address, coordinates
- Photos (multiple)
- Ratings and reviews
- Hours of operation
- Phone number, website
- Price level

**Authentication**: API key in query parameter

**Rate Limits**: Project-specific quotas (configurable in console)

**Documentation**: https://developers.google.com/maps/documentation/places

**API Key Setup**:
1. Go to https://console.cloud.google.com/
2. Create project
3. Enable "Places API"
4. Create API key
5. Restrict key to Places API
6. Add to .env: `GOOGLE_PLACES_API_KEY=your_key_here`

**Implementation**:
- iOS: `POIImageService.swift` (fetchFromGooglePlaces)
- Android: Planned

**Example Request**:
```
GET https://maps.googleapis.com/maps/api/place/textsearch/json?
  query=Golden%20Gate%20Bridge&
  location=37.8199,-122.4783&
  radius=1000&
  key=YOUR_API_KEY
```

**Example Response**:
```json
{
  "results": [{
    "place_id": "ChIJw____96GhYAR5YF-xqVw",
    "name": "Golden Gate Bridge",
    "rating": 4.8,
    "user_ratings_total": 123456,
    "photos": [{
      "photo_reference": "xyz123...",
      "height": 1024,
      "width": 768
    }]
  }]
}
```

## API Usage Patterns

### Image Fetch Flow
```
1. Check memory cache (NSCache/LruCache)
   ├─ HIT → Return cached images
   └─ MISS ↓

2. Check disk cache (FileManager/Internal Storage)
   ├─ HIT (not expired) → Load from disk, cache in memory
   └─ MISS or EXPIRED ↓

3. Try Wikipedia Commons API (FREE, unlimited)
   ├─ SUCCESS → Cache to memory + disk, return
   └─ NO IMAGES ↓

4. Try Yelp Fusion API (FREE, 5,000/day)
   ├─ SUCCESS → Cache to memory + disk, return
   └─ NO IMAGES ↓

5. Try Google Places API (PAID, last resort)
   ├─ SUCCESS → Cache to memory + disk, return
   └─ FAILURE → Show category placeholder icon
```

### Content Enrichment Flow
```
1. Check enrichment cache
   ├─ HIT (fresh) → Return cached data
   └─ MISS or STALE ↓

2. Fetch Wikipedia article/summary (FREE)
   ├─ SUCCESS → Extract facts, stories
   └─ FAILURE → Continue with other sources

3. Fetch Yelp business data (FREE)
   ├─ SUCCESS → Extract reviews, tips
   └─ FAILURE → Continue

4. Fetch weather data (FREE)
   ├─ SUCCESS → Add weather context
   └─ FAILURE → Continue

5. Fetch news articles (FREE)
   ├─ SUCCESS → Add current events
   └─ FAILURE → Continue

6. Aggregate all data → Cache → Return
```

## Error Handling

### API Error Responses

**Common HTTP Status Codes**:
- `200 OK` - Success
- `400 Bad Request` - Invalid parameters
- `401 Unauthorized` - Invalid/missing API key
- `403 Forbidden` - API key lacks permissions
- `404 Not Found` - Resource doesn't exist
- `429 Too Many Requests` - Rate limit exceeded
- `500 Internal Server Error` - API service issue
- `503 Service Unavailable` - API temporarily down

**Handling Strategy**:
1. Log error details (status code, message)
2. Don't retry on 4xx errors (client errors)
3. Retry with exponential backoff on 5xx errors
4. Fall back to next source in chain
5. Show graceful degradation (placeholders)
6. Never expose API errors to end users

### Rate Limit Handling

**When rate limit hit (429)**:
1. Log which API hit limit
2. Calculate reset time (from response headers)
3. Queue request for retry after reset
4. Fall back to next source immediately
5. Show cached data if available

## API Key Management

### Security Best Practices
- ✅ Store keys in .env file (NOT in code)
- ✅ Add .env to .gitignore
- ✅ Use environment variables at runtime
- ✅ Restrict API keys to specific APIs (Google Console)
- ✅ Restrict by bundle ID (iOS) or package name (Android)
- ✅ Rotate keys periodically
- ❌ Never commit keys to version control
- ❌ Never log full API keys
- ❌ Never expose keys in client-side code

### Future: Server-Side API Keys
Move API calls to backend server to:
- Keep keys completely secret
- Share caching across all users
- Implement centralized rate limiting
- Monitor usage and costs
- A/B test different sources

## Monitoring and Analytics

### Metrics to Track (Planned)

**API Usage**:
- Requests per API per day/week/month
- Cache hit rate (% requests served from cache)
- Average response time per API
- Error rate per API

**Cost Tracking**:
- Estimated daily/monthly costs
- Cost per user
- Cost per tour
- Cost savings from caching

**Performance**:
- Time to first image
- Time to first narration
- POI search latency
- Enrichment processing time

### Implementation
- Phase 1 (Current): Console logs only
- Phase 2 (Android): Local analytics dashboard
- Phase 3 (Backend): Centralized monitoring (e.g., Datadog, New Relic)

## API Documentation Links

| API | Documentation | Rate Limits | Pricing |
|-----|---------------|-------------|---------|
| Yelp | [docs](https://www.yelp.com/developers/documentation/v3) | 5,000/day | FREE |
| Wikipedia | [docs](https://www.mediawiki.org/wiki/API:Main_page) | Unlimited | FREE |
| OpenWeatherMap | [docs](https://openweathermap.org/api) | 1,000/day | FREE |
| News API | [docs](https://newsapi.org/docs) | 100/day | FREE |
| Google Places | [docs](https://developers.google.com/maps/documentation/places) | Quota-based | PAID |
