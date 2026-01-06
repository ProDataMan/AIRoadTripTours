# Server-Side Caching Architecture

## Overview

Build a centralized backend API to handle POI data caching, image storage, and API aggregation for both iOS and Android clients.

## Goals

1. **Cost Reduction**: Share cached data across all users (1 API call serves 1000s of users)
2. **Security**: Keep API keys server-side only
3. **Performance**: Reduce client-side API latency with pre-cached data
4. **Cross-Platform**: Single source of truth for iOS and Android
5. **Analytics**: Track usage, costs, and performance centrally
6. **Scalability**: Handle growing user base efficiently

## Architecture Diagram

```
┌─────────────────┐         ┌─────────────────┐
│   iOS Client    │         │ Android Client  │
│   (SwiftUI)     │         │ (Jetpack Compose│
└────────┬────────┘         └────────┬────────┘
         │                           │
         │  HTTPS (JSON)            │
         └───────────┬───────────────┘
                     │
         ┌───────────▼───────────┐
         │   Load Balancer       │
         │   (AWS ALB / Nginx)   │
         └───────────┬───────────┘
                     │
         ┌───────────▼───────────┐
         │   API Server          │
         │   (Node.js/FastAPI)   │
         │   - Auth middleware   │
         │   - Rate limiting     │
         │   - Request routing   │
         └───────────┬───────────┘
                     │
         ┌───────────┴───────────┐
         │                       │
    ┌────▼────┐           ┌─────▼─────┐
    │  Redis  │           │ PostgreSQL│
    │  Cache  │           │ Database  │
    │         │           │           │
    │ Hot     │           │ POI Data  │
    │ Data    │           │ Metadata  │
    │ 1-7 days│           │ User Data │
    └────┬────┘           └─────┬─────┘
         │                      │
         │              ┌───────▼───────┐
         │              │  External APIs│
         │              │               │
         │              │ • Yelp        │
         │              │ • Wikipedia   │
         │              │ • Weather     │
         │              │ • News        │
         │              │ • Google      │
         │              └───────────────┘
         │
    ┌────▼────┐
    │   S3    │
    │ Storage │
    │         │
    │ POI     │
    │ Images  │
    │ CDN     │
    └─────────┘
```

## Technology Stack Options

### Option 1: Node.js Stack (Recommended for MVP)

**Pros**: Fast development, JavaScript ecosystem, great for JSON APIs
**Cons**: Less type-safe than alternatives

```
- Runtime: Node.js 20+
- Framework: Express.js or Fastify
- Database: PostgreSQL 15+
- Cache: Redis 7+
- ORM: Prisma or TypeORM
- Storage: AWS S3 or Cloudflare R2
- Deployment: Docker + AWS ECS / Render / Railway
```

### Option 2: Python Stack (Best for AI/ML Integration)

**Pros**: Excellent for future AI features, strong typing with Pydantic
**Cons**: Slightly slower than Node.js

```
- Runtime: Python 3.11+
- Framework: FastAPI (async, fast, type-safe)
- Database: PostgreSQL 15+
- Cache: Redis 7+
- ORM: SQLAlchemy 2.0
- Storage: AWS S3
- Deployment: Docker + AWS ECS / Render
```

### Option 3: Go Stack (Best for Performance)

**Pros**: Extremely fast, efficient, great concurrency
**Cons**: Steeper learning curve

```
- Runtime: Go 1.21+
- Framework: Fiber or Gin
- Database: PostgreSQL 15+
- Cache: Redis 7+
- ORM: GORM
- Storage: AWS S3
- Deployment: Docker + AWS ECS
```

## Recommendation: **FastAPI (Python)**

**Rationale**:
- Type-safe with Pydantic models
- Automatic API documentation (Swagger/ReDoc)
- Fast async performance
- Easy AI/LLM integration for future features
- Great for JSON APIs
- Strong PostgreSQL support

## Database Schema

### PostgreSQL Tables

```sql
-- POIs table (core data)
CREATE TABLE pois (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    osm_id BIGINT UNIQUE,  -- OpenStreetMap ID
    name TEXT NOT NULL,
    category TEXT NOT NULL,  -- restaurant, museum, etc.
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    description TEXT,
    tags TEXT[],  -- Array of tags
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),

    -- Spatial index for location queries
    location GEOGRAPHY(POINT, 4326)
);

CREATE INDEX idx_pois_location ON pois USING GIST(location);
CREATE INDEX idx_pois_category ON pois(category);

-- POI enrichments (from APIs)
CREATE TABLE poi_enrichments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    poi_id UUID REFERENCES pois(id) ON DELETE CASCADE,
    source TEXT NOT NULL,  -- 'yelp', 'wikipedia', 'google'
    data JSONB NOT NULL,   -- Flexible JSON storage
    fetched_at TIMESTAMP DEFAULT NOW(),
    expires_at TIMESTAMP,  -- Cache expiration

    UNIQUE(poi_id, source)
);

CREATE INDEX idx_enrichments_poi ON poi_enrichments(poi_id);
CREATE INDEX idx_enrichments_expires ON poi_enrichments(expires_at);

-- POI images
CREATE TABLE poi_images (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    poi_id UUID REFERENCES pois(id) ON DELETE CASCADE,
    source TEXT NOT NULL,  -- 'yelp', 'wikipedia', 'google'
    original_url TEXT NOT NULL,
    s3_key TEXT,  -- S3 object key if stored
    thumbnail_s3_key TEXT,  -- Thumbnail version
    width INTEGER,
    height INTEGER,
    caption TEXT,
    attribution TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_images_poi ON poi_images(poi_id);

-- Weather cache
CREATE TABLE weather_cache (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    weather_data JSONB NOT NULL,
    fetched_at TIMESTAMP DEFAULT NOW(),
    expires_at TIMESTAMP NOT NULL,

    -- Composite index for location-based lookup
    UNIQUE(latitude, longitude, fetched_at)
);

CREATE INDEX idx_weather_location ON weather_cache(latitude, longitude);
CREATE INDEX idx_weather_expires ON weather_cache(expires_at);

-- News cache
CREATE TABLE news_cache (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    poi_id UUID REFERENCES pois(id) ON DELETE CASCADE,
    query TEXT NOT NULL,
    articles JSONB NOT NULL,
    fetched_at TIMESTAMP DEFAULT NOW(),
    expires_at TIMESTAMP NOT NULL,

    UNIQUE(poi_id, query)
);

CREATE INDEX idx_news_poi ON news_cache(poi_id);
CREATE INDEX idx_news_expires ON news_cache(expires_at);

-- API usage tracking
CREATE TABLE api_usage (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    api_name TEXT NOT NULL,  -- 'yelp', 'wikipedia', 'google', etc.
    endpoint TEXT,
    request_count INTEGER DEFAULT 1,
    date DATE NOT NULL DEFAULT CURRENT_DATE,

    UNIQUE(api_name, endpoint, date)
);

CREATE INDEX idx_usage_date ON api_usage(date);
CREATE INDEX idx_usage_api ON api_usage(api_name);

-- User analytics (optional for future)
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    device_id TEXT UNIQUE NOT NULL,
    platform TEXT NOT NULL,  -- 'ios', 'android'
    app_version TEXT,
    created_at TIMESTAMP DEFAULT NOW(),
    last_seen_at TIMESTAMP DEFAULT NOW()
);

-- Tour history (synced from clients)
CREATE TABLE tour_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES users(id),
    tour_name TEXT NOT NULL,
    started_at TIMESTAMP NOT NULL,
    completed_at TIMESTAMP,
    duration_minutes INTEGER,
    distance_miles DOUBLE PRECISION,
    pois_visited INTEGER,
    route_coordinates JSONB  -- Array of [lat, lon] pairs
);

CREATE INDEX idx_history_user ON tour_history(user_id);
CREATE INDEX idx_history_date ON tour_history(started_at);
```

### Redis Cache Structure

```
# POI basic data (1 hour TTL)
poi:{poi_id} → JSON string

# POI enrichment data (24 hours TTL)
poi:{poi_id}:enrichment:{source} → JSON string

# POI images (7 days TTL)
poi:{poi_id}:images → JSON array

# Search results (15 minutes TTL)
search:{lat},{lon},{radius},{categories} → JSON array of POI IDs

# Weather data (1 hour TTL)
weather:{lat},{lon} → JSON string

# News articles (6 hours TTL)
news:{poi_id} → JSON array

# API rate limit counters (24 hour TTL)
ratelimit:{api_name}:{date} → integer count
```

## API Endpoints

### POI Endpoints

```
GET /api/v1/pois/search
  Query params:
    - lat: latitude (required)
    - lon: longitude (required)
    - radius: search radius in miles (default: 25)
    - categories: comma-separated categories (optional)
    - limit: max results (default: 50, max: 100)

  Response:
    {
      "pois": [
        {
          "id": "uuid",
          "name": "Golden Gate Bridge",
          "category": "attraction",
          "location": {"lat": 37.8199, "lon": -122.4783},
          "distance": 2.5,  // miles from search point
          "description": "Iconic suspension bridge...",
          "tags": ["landmark", "bridge"]
        }
      ],
      "total": 42,
      "cached": true  // indicates if served from cache
    }

GET /api/v1/pois/{poi_id}
  Response:
    {
      "poi": {...},  // full POI data
      "enrichments": {
        "yelp": {...},
        "wikipedia": {...}
      },
      "images": [...],
      "weather": {...},  // if location-based
      "news": [...]
    }

GET /api/v1/pois/{poi_id}/images
  Response:
    {
      "images": [
        {
          "id": "uuid",
          "url": "https://cdn.example.com/images/...",
          "thumbnail_url": "https://cdn.example.com/thumbnails/...",
          "source": "yelp",
          "width": 1024,
          "height": 768,
          "caption": "...",
          "attribution": "..."
        }
      ]
    }
```

### Enrichment Endpoints

```
GET /api/v1/pois/{poi_id}/enrichment
  Query params:
    - sources: comma-separated sources (yelp,wikipedia,weather,news)
    - force_refresh: boolean (default: false)

  Response:
    {
      "poi_id": "uuid",
      "enrichments": {
        "yelp": {
          "rating": 4.5,
          "review_count": 1234,
          "price_level": "$$",
          "photos": [...]
        },
        "wikipedia": {
          "summary": "...",
          "article_url": "...",
          "facts": [...]
        },
        "weather": {
          "temperature": 72,
          "description": "Clear sky",
          "humidity": 65
        },
        "news": {
          "articles": [...]
        }
      },
      "cached_at": "2025-01-06T10:00:00Z"
    }
```

### Weather Endpoint

```
GET /api/v1/weather
  Query params:
    - lat: latitude (required)
    - lon: longitude (required)

  Response:
    {
      "current": {
        "temperature": 72.5,
        "feels_like": 75.0,
        "description": "Clear sky",
        "humidity": 65,
        "wind_speed": 12.5
      },
      "forecast": [...],
      "cached_at": "2025-01-06T10:00:00Z"
    }
```

### Analytics Endpoints

```
GET /api/v1/analytics/usage
  Query params:
    - start_date: YYYY-MM-DD
    - end_date: YYYY-MM-DD
    - api: filter by API name (optional)

  Response:
    {
      "total_requests": 12345,
      "by_api": {
        "yelp": 5000,
        "wikipedia": 3000,
        "weather": 2000,
        "news": 100,
        "google": 2245
      },
      "estimated_cost": 15.50
    }
```

## Caching Strategy

### Cache Hierarchy

```
1. Redis (Hot Cache - 15min to 7 days)
   ├─ Search results: 15 minutes
   ├─ POI data: 1 hour
   ├─ Weather: 1 hour
   ├─ News: 6 hours
   ├─ Enrichments: 24 hours
   └─ Images: 7 days

2. PostgreSQL (Persistent Cache - 30 days)
   ├─ POI enrichments
   ├─ POI images (metadata)
   ├─ Weather cache
   └─ News cache

3. S3 (Image Storage - Permanent)
   ├─ Original images
   └─ Thumbnails (resized)
```

### Cache Invalidation Rules

1. **POI Data**: Refresh when 24 hours old
2. **Weather**: Refresh when 1 hour old
3. **News**: Refresh when 6 hours old
4. **Images**: Keep for 30 days, then check if still referenced
5. **Search Results**: Refresh when 15 minutes old

### Cache Warming Strategy

Pre-fetch popular POIs:
- Tourist attractions in major cities
- POIs with high search frequency
- POIs along popular routes

## Rate Limiting

### API Rate Limits (Server-Side)

```python
# Daily quotas
RATE_LIMITS = {
    "yelp": 5000,        # 5,000/day
    "weather": 1000,     # 1,000/day
    "news": 100,         # 100/day
    "google": 1000,      # Conservative limit (paid)
    "wikipedia": None    # Unlimited (but be respectful)
}

# Client rate limits (per device)
CLIENT_RATE_LIMIT = {
    "requests_per_minute": 60,
    "requests_per_hour": 300
}
```

### Implementation

```python
from fastapi import HTTPException
import redis

redis_client = redis.Redis()

async def check_rate_limit(api_name: str):
    key = f"ratelimit:{api_name}:{date.today()}"
    current = redis_client.get(key) or 0

    if RATE_LIMITS[api_name] and current >= RATE_LIMITS[api_name]:
        raise HTTPException(
            status_code=429,
            detail=f"{api_name} daily quota exceeded"
        )

    redis_client.incr(key)
    redis_client.expire(key, 86400)  # 24 hours
```

## Migration Plan

### Phase 1: Parallel Operation (Weeks 1-2)
- Deploy server with basic POI search
- Clients continue using direct API calls
- Server starts building cache
- No client changes required

### Phase 2: Hybrid Mode (Weeks 3-4)
- Clients check server cache first
- Fall back to direct API calls on cache miss
- Server continues learning popular POIs
- Gradual traffic shift to server

### Phase 3: Server-First (Weeks 5-6)
- All POI requests go through server
- Direct API calls only for emergency fallback
- Remove API keys from client apps
- Monitor for missing data

### Phase 4: Server-Only (Week 7+)
- Remove client-side API integrations
- Server is single source of truth
- Full analytics and monitoring
- Cost optimization complete

## Cost Analysis

### Current (Client-Side)
```
Assumptions: 1,000 active users, 10 POIs per user per day

Google Places:
- 10,000 POI searches/day × $0.032 = $320/day
- 10,000 image requests/day × $0.007 = $70/day
Total: $390/day = $11,700/month
```

### Future (Server-Side)
```
Same assumptions, but 80% cache hit rate

Google Places:
- 2,000 API calls/day (20% cache miss) × $0.032 = $64/day
- 2,000 image requests/day × $0.007 = $14/day

Server Infrastructure:
- AWS EC2 t3.medium: $30/month
- PostgreSQL RDS t3.micro: $15/month
- Redis ElastiCache t3.micro: $13/month
- S3 storage (10GB images): $0.30/month
- CloudFront CDN: $10/month

Total: $78/day (API) + $68.30/month (infra) = ~$2,400/month

Savings: $11,700 - $2,400 = $9,300/month (80% reduction)
```

### With FREE APIs First
```
Google Places becomes last resort:
- 200 API calls/day (2% fallback) × $0.032 = $6.40/day

Total: $192/month (API) + $68.30/month (infra) = ~$260/month

Savings: $11,700 - $260 = $11,440/month (98% reduction)
```

## Deployment

### Docker Compose (Development)

```yaml
version: '3.8'

services:
  api:
    build: .
    ports:
      - "8000:8000"
    environment:
      - DATABASE_URL=postgresql://user:pass@db:5432/airoadtrip
      - REDIS_URL=redis://redis:6379
      - AWS_S3_BUCKET=airoadtrip-images
    depends_on:
      - db
      - redis

  db:
    image: postgres:15
    environment:
      - POSTGRES_DB=airoadtrip
      - POSTGRES_USER=user
      - POSTGRES_PASSWORD=pass
    volumes:
      - postgres_data:/var/lib/postgresql/data

  redis:
    image: redis:7-alpine
    volumes:
      - redis_data:/data

volumes:
  postgres_data:
  redis_data:
```

### Production (AWS)

```
1. API: ECS Fargate (auto-scaling)
2. Database: RDS PostgreSQL (Multi-AZ)
3. Cache: ElastiCache Redis (cluster mode)
4. Storage: S3 + CloudFront CDN
5. Load Balancer: Application Load Balancer
6. Monitoring: CloudWatch + DataDog
```

## Security

1. **API Keys**: Server-side only, never expose to clients
2. **Client Auth**: JWT tokens or API keys per device
3. **Rate Limiting**: Per-device and global limits
4. **HTTPS Only**: TLS 1.3, HSTS headers
5. **Input Validation**: Pydantic models, SQL injection prevention
6. **CORS**: Restrict to mobile app domains
7. **Secrets Management**: AWS Secrets Manager or HashiCorp Vault

## Monitoring

### Metrics to Track

```
- API latency (p50, p95, p99)
- Cache hit rate per endpoint
- Database query performance
- API error rates
- External API usage and costs
- Active users
- Popular POIs
- Search patterns
```

### Alerts

```
- API latency > 1 second (p95)
- Cache hit rate < 70%
- External API quota > 80%
- Error rate > 1%
- Database connections > 80%
```

## Next Steps

1. **Week 1**: Set up FastAPI skeleton, PostgreSQL schema
2. **Week 2**: Implement POI search and enrichment endpoints
3. **Week 3**: Add Redis caching layer
4. **Week 4**: Image storage with S3
5. **Week 5**: Deploy to staging, load testing
6. **Week 6**: iOS client integration
7. **Week 7**: Android client integration
8. **Week 8**: Production deployment, monitoring

## Code Structure

```
backend/
├── app/
│   ├── main.py              # FastAPI app
│   ├── config.py            # Settings, env vars
│   ├── models/              # Pydantic models
│   ├── database/            # SQLAlchemy models
│   ├── api/
│   │   ├── v1/
│   │   │   ├── pois.py      # POI endpoints
│   │   │   ├── enrichment.py
│   │   │   ├── weather.py
│   │   │   └── analytics.py
│   ├── services/
│   │   ├── poi_service.py
│   │   ├── yelp_service.py
│   │   ├── wikipedia_service.py
│   │   ├── weather_service.py
│   │   ├── news_service.py
│   │   └── cache_service.py
│   └── utils/
│       ├── redis_client.py
│       ├── s3_client.py
│       └── rate_limiter.py
├── tests/
├── alembic/                 # Database migrations
├── Dockerfile
├── docker-compose.yml
└── requirements.txt
```
