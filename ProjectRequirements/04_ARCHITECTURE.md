# iOS Architecture

## Architecture Pattern
**MVVM (Model-View-ViewModel)** with SwiftUI's Observable pattern

## Module Structure

```
AIRoadTripTours/
├── AIRoadTripToursCore/          # Shared models and utilities
│   ├── Models/                    # Data models (POI, Narration, etc.)
│   ├── Extensions/                # Swift extensions
│   └── Utilities/                 # Helper functions
│
├── AIRoadTripToursServices/       # Business logic and API services
│   ├── POIRepository              # POI data management
│   ├── POIImageService            # Image fetching with fallback chain
│   ├── YelpService                # Yelp API integration
│   ├── WikipediaService           # Wikipedia API integration
│   ├── OpenWeatherMapService      # Weather API integration
│   ├── NewsService                # News API integration
│   ├── ImageDiskCache             # Persistent image caching
│   ├── EnrichedContentGenerator   # AI narrative generation
│   └── ServiceConfiguration       # API key management
│
└── AIRoadTripToursApp/            # UI and app-level logic
    ├── Views/                     # SwiftUI views
    ├── AudioTourManager           # Tour playback coordination
    ├── ProximityMonitor           # Location-based triggers
    ├── AppState                   # Global app state
    └── Storage/                   # Persistence utilities
```

## Key Design Patterns

### 1. Actor-Based Concurrency
- All services are `actor` types for thread safety
- Prevents data races in concurrent operations
- Examples: `ImageDiskCache`, `YelpService`, `WikipediaService`

### 2. Protocol-Oriented Design
- Define protocols for testability and flexibility
- Repository pattern for data access
- Service protocols for API clients

### 3. Multi-Tier Caching
```
Memory (NSCache) → Disk (FileManager) → Network (APIs)
```

### 4. Chain of Responsibility
Image sources checked in order: Wikipedia → Yelp → Google

### 5. Observable Pattern
- `@Observable` macro for state management
- `@Environment` for dependency injection
- SwiftUI automatic UI updates

## Data Flow

```
User Action (View)
    ↓
AppState / Manager
    ↓
Service Layer (APIs)
    ↓
Cache Check
    ↓
Network Request (if cache miss)
    ↓
Update Cache
    ↓
Return Data
    ↓
Update UI (SwiftUI)
```

## Android Architecture (Planned)

Same principles with platform-appropriate implementations:
- MVVM with Jetpack Compose
- Kotlin Coroutines (instead of actors)
- Hilt/Koin for dependency injection
- Room database (instead of FileManager)
- Retrofit for API clients
- Coil for image loading
