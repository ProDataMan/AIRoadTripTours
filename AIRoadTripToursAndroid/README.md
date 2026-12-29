# AI Road Trip Tours - Android

Android implementation of AI Road Trip Tours using Kotlin and Jetpack Compose.

## Project Structure

This is a multi-module Android application using Clean Architecture principles:

```
AIRoadTripToursAndroid/
├── app/                    # Main application module (UI, Navigation, DI)
├── core/                   # Shared models, utilities, extensions
├── data/                   # Data layer (repositories, API clients, local storage)
└── domain/                 # Business logic layer (use cases, services)
```

## Technology Stack

- **Language**: Kotlin 1.9.20
- **UI**: Jetpack Compose with Material Design 3
- **Architecture**: MVVM + Clean Architecture
- **Dependency Injection**: Hilt
- **Concurrency**: Kotlin Coroutines + Flow
- **Networking**: Retrofit + OkHttp + Moshi
- **Local Storage**: Room Database + DataStore
- **Image Loading**: Coil
- **Location**: Google Play Services Location
- **Maps**: Google Maps Compose
- **Testing**: JUnit, Mockk, Turbine

## Requirements

- Android Studio Hedgehog (2023.1.1) or later
- Android SDK 34
- Minimum SDK 29 (Android 10)
- JDK 17

## Setup

### 1. Clone and Open Project

```bash
cd AIRoadTripToursAndroid
```

Open the project in Android Studio.

### 2. Configure API Keys

Copy `gradle.properties.example` to `gradle.properties` (gitignored, never commit it) and add your API keys:

```properties
GOOGLE_PLACES_API_KEY=your_google_api_key_here
YELP_API_KEY=your_yelp_api_key_here
OPENWEATHERMAP_API_KEY=your_openweathermap_api_key_here
NEWS_API_KEY=your_news_api_key_here
```

See [`../GETTING_API_KEYS.md`](../GETTING_API_KEYS.md) for detailed instructions on obtaining API keys.

### 3. Build Project

```bash
./gradlew build
```

Or use Android Studio's Build menu.

### 4. Run App

- Connect an Android device or start an emulator
- Click Run (Shift+F10) or use:

```bash
./gradlew installDebug
```

## Module Details

### app

Main application module containing:
- Jetpack Compose UI screens
- Navigation graph
- Hilt dependency injection setup
- Application class
- Theme and styling

### core

Shared models and utilities:
- `POI`, `POIImage`, `Tour`, `UserProfile` models
- `Narration`, `WeatherData` models
- `Result` wrapper for error handling
- Extension functions
- Constants

### data

Data layer implementation:
- Repositories (POI, Image, Tour, User)
- API services (Yelp, Wikipedia, Weather, News, Google Places)
- Room database DAOs and entities
- DataStore for preferences
- Image disk cache
- Network interceptors

### domain

Business logic layer:
- Use cases (SearchPOIs, GetPOIImages, GenerateNarration)
- Services (AudioTourManager, ProximityMonitor, LocationService)
- Business rules and validation

## Architecture

### MVVM + Clean Architecture

```
UI (Composables)
    ↓
ViewModels (StateFlow)
    ↓
Use Cases (Business Logic)
    ↓
Repositories (Data Abstraction)
    ↓
Data Sources (Network, Database, Cache)
```

### Data Flow

```
User Action → ViewModel → UseCase → Repository → Cache/Network → Database
                    ↑                                            ↓
                    └────────── StateFlow Update ←──────────────┘
```

### Caching Strategy

Multi-tier caching matching iOS implementation:

1. **Memory** (LruCache) - Session cache
2. **Room Database** - Persistent cache
3. **Disk Files** - Image cache (30-day TTL)
4. **Network** (APIs) - Last resort

## API Integration

### Multi-Source Fallback Chain

For cost optimization, APIs are called in this order:

1. **Cache** (memory/disk) - FREE, instant
2. **Wikipedia** - FREE, unlimited
3. **Yelp** - FREE, 5,000/day
4. **OpenWeatherMap** - FREE, 1,000/day
5. **News API** - FREE, 100/day
6. **Google Places** - PAID, last resort only

## Features (Planned)

### Current Status

✅ Project structure created
✅ Core models implemented
✅ Multi-module architecture
✅ Theme and navigation setup
⏳ Data layer (in progress)
⏳ Domain layer (in progress)
⏳ UI components (in progress)

### Feature Parity with iOS

Target: 100% feature parity with iOS app

- [ ] POI Discovery and Search
- [ ] Multi-source Image Fetching
- [ ] Audio Tour Narration with TextToSpeech
- [ ] Proximity-Based Triggers
- [ ] Multi-Tier Caching
- [ ] User Profiles and Interests
- [ ] Tour History
- [ ] Onboarding Flow
- [ ] Map Integration with Google Maps
- [ ] Cost Optimization

## Building

### Debug Build

```bash
./gradlew assembleDebug
```

### Release Build

```bash
./gradlew assembleRelease
```

### Run Tests

```bash
./gradlew test
./gradlew connectedAndroidTest
```

## Code Style

This project follows Kotlin coding conventions:

- Use `val` over `var` when possible
- Prefer immutable data structures
- Use meaningful variable names
- Follow Clean Architecture principles
- Write unit tests for business logic
- Use Compose preview functions

## Dependencies

Key dependencies and versions:

- Kotlin: 1.9.20
- Compose: 1.5.4
- Hilt: 2.48
- Retrofit: 2.9.0
- Room: 2.6.0
- Coil: 2.5.0
- Google Play Services: 21.0.1

See `build.gradle.kts` files for complete dependency list.

## Testing

### Unit Tests

Located in `src/test/`:
- ViewModel tests
- Repository tests
- Use case tests
- Model tests

### Integration Tests

Located in `src/androidTest/`:
- UI tests with Compose Testing
- Database tests
- API integration tests

## Contributing

1. Follow the existing architecture and patterns
2. Write tests for new features
3. Update documentation
4. Ensure feature parity with iOS app

## Cross-Platform Development

This Android app mirrors the iOS app for feature parity:

- Same POI models and data structures
- Same multi-source API strategy
- Same caching approach
- Same narration phases and proximity triggers

See `../ProjectRequirements/` for full project documentation.

## Server-Side API (Future)

A backend server is planned to share cached data between iOS and Android:

- FastAPI (Python) backend
- PostgreSQL + Redis caching
- S3 image storage
- Cost reduction from $11,700/month → $260/month

See `../ProjectRequirements/05_SERVER_ARCHITECTURE.md` for details.

## License

Proprietary - All rights reserved

## Support

For API key setup: See [`../GETTING_API_KEYS.md`](../GETTING_API_KEYS.md)
For architecture: See `../ProjectRequirements/06_ANDROID_ARCHITECTURE.md`
For features: See `../ProjectRequirements/02_FEATURES.md`
