> **Historical snapshot.** Kept for reference only, so it may not describe the current code. For current state see [HANDOFF.md](../docs/handoff/HANDOFF.md), and for which docs are current see [CONTEXT.md](../docs/handoff/CONTEXT.md).

# Android Feature Parity Checklist

## Overview

This document tracks the Android app's progress toward complete feature parity with the iOS app. The iOS app is fully functional with all Phase 1-4 features complete.

---

## Current Status Summary

| Layer | iOS Status | Android Status | Completion |
|-------|-----------|----------------|-----------|
| **Data Layer** | ✅ Complete | ✅ Complete | 100% |
| **Domain Layer** | ✅ Complete | ❌ Not Started | 0% |
| **Presentation Layer** | ✅ Complete | 🚧 Skeleton Only | 5% |
| **Services** | ✅ Complete | ❌ Not Started | 0% |

**Overall Android Progress: 26%** (Data layer complete, rest pending)

---

## Layer-by-Layer Breakdown

### 1. Data Layer ✅ 100% Complete

| Feature | iOS | Android | Notes |
|---------|-----|---------|-------|
| Repository Pattern | ✅ | ✅ | POI, Tour, UserProfile repos |
| API Services | ✅ | ✅ | Wikipedia, Google Places, Open-Meteo, News |
| Three-Tier Caching | ✅ | ✅ | Memory → Disk → Network |
| Room Database | ✅ | ✅ | POI entities with DAOs |
| DataStore Preferences | ✅ | ✅ | User settings |
| Multi-Source Fallback | ✅ | ✅ | Wikipedia → Google Places |
| Dependency Injection | ✅ | ✅ | Hilt modules |
| Unit Tests | ✅ | ✅ | Repository tests with MockK |

**Status:** Complete and tested

---

### 2. Domain Layer ❌ 0% Complete

| Feature | iOS | Android | Priority |
|---------|-----|---------|----------|
| **Business Logic** |
| AudioTourManager | ✅ | ❌ | P0 - Critical |
| ProximityMonitor | ✅ | ❌ | P0 - Critical |
| RangeEstimator | ✅ | ❌ | P1 - High |
| TourPlanner | ✅ | ❌ | P1 - High |
| NarrationQueueManager | ✅ | ❌ | P0 - Critical |
| **Use Cases** |
| GetPOIsNearby | ✅ | ❌ | P0 |
| CreateTour | ✅ | ❌ | P1 |
| GenerateNarration | ✅ | ❌ | P0 |
| MonitorProximity | ✅ | ❌ | P0 |
| CalculateRange | ✅ | ❌ | P1 |
| OptimizeRoute | ✅ | ❌ | P2 - Medium |
| **Services** |
| LocationService | ✅ | ❌ | P0 - Critical |
| AudioPlaybackService | ✅ | ❌ | P0 - Critical |
| TTSService | ✅ | ❌ | P1 - High |
| NavigationService | ✅ | ❌ | P2 - Medium |

**Files Needed:** ~15 Kotlin files (~3,000 lines)

---

### 3. Presentation Layer 🚧 5% Complete

| Screen | iOS | Android | Status |
|--------|-----|---------|--------|
| **Core Screens** |
| OnboardingScreen | ✅ | 🚧 | Placeholder |
| DiscoverScreen | ✅ | 🚧 | Placeholder |
| POIDetailScreen | ✅ | 🚧 | Placeholder |
| TourScreen | ✅ | 🚧 | Placeholder |
| ActiveTourScreen | ✅ | ❌ | Not created |
| AudioTourScreen | ✅ | ❌ | Not created |
| ProfileScreen | ✅ | 🚧 | Placeholder |
| **Additional Screens** |
| ToursListScreen | ✅ | ❌ | Not created |
| TourHistoryScreen | ✅ | ❌ | Not created |
| UserPreferencesScreen | ✅ | ❌ | Not created |
| OfflineDownloadsScreen | ✅ | ❌ | Not created |
| **ViewModels** |
| OnboardingViewModel | ✅ | ❌ | Not created |
| DiscoverViewModel | ✅ | ❌ | Not created |
| POIDetailViewModel | ✅ | ❌ | Not created |
| TourViewModel | ✅ | ❌ | Not created |
| AudioTourViewModel | ✅ | ❌ | Not created |
| ProfileViewModel | ✅ | ❌ | Not created |
| **UI Components** |
| POI Card | ✅ | ❌ | Not created |
| Map View | ✅ | ❌ | Not created |
| Audio Controls | ✅ | ❌ | Not created |
| Category Filters | ✅ | ❌ | Not created |
| Range Indicator | ✅ | ❌ | Not created |

**Files Needed:** ~20 Kotlin files (~5,000 lines)

---

### 4. Core Features Checklist

#### Phase 1: User Profile & Vehicle Management

| Feature | iOS | Android |
|---------|-----|---------|
| User profile creation | ✅ | ❌ |
| Email & display name | ✅ | ✅ (model only) |
| Interest selection (10 categories) | ✅ | ❌ |
| EV profile management | ✅ | ❌ |
| Battery capacity & range | ✅ | ✅ (model only) |
| Charging port types | ✅ | ✅ (model only) |
| Multiple vehicles per user | ✅ | ❌ |
| Active vehicle selection | ✅ | ❌ |
| Persistent storage | ✅ | 🚧 (DataStore ready) |

#### Phase 2: POI Discovery & Management

| Feature | iOS | Android |
|---------|-----|---------|
| Location-based search | ✅ | ✅ (repo ready) |
| 15 POI categories | ✅ | ✅ (models ready) |
| Category filtering | ✅ | ❌ |
| Interest-based personalization | ✅ | ❌ |
| Distance calculation | ✅ | ✅ (model ready) |
| Rating & price filtering | ✅ | ❌ |
| Tag search | ✅ | ❌ |
| Favorite POIs | ✅ | ❌ |
| POI detail view | ✅ | ❌ |
| Multi-source API data | ✅ | ✅ (repo ready) |

#### Phase 3: Tour Planning & Navigation

| Feature | iOS | Android |
|---------|-----|---------|
| Create tour from POIs | ✅ | ❌ |
| Waypoint sequencing | ✅ | ❌ |
| Tour distance & duration | ✅ | ❌ |
| Range validation | ✅ | ❌ |
| Charging stop insertion | ✅ | ❌ |
| EV charger search | ✅ | ❌ |
| Route optimization | ✅ | ❌ |
| Tour save/load | ✅ | 🚧 (repo ready) |
| Tour history | ✅ | ❌ |
| Active tour tracking | ✅ | ❌ |

#### Phase 4: Narration Engine

| Feature | iOS | Android |
|---------|-----|---------|
| Proximity monitoring | ✅ | ❌ |
| Narration timing (3-5 min teaser) | ✅ | ❌ |
| Detailed narration (1-2 min) | ✅ | ❌ |
| Arrival prompt (< 1 min) | ✅ | ❌ |
| AI content generation | ✅ | ❌ |
| Text-to-speech | ✅ | ❌ |
| Audio playback | ✅ | ❌ |
| Playback controls (play/pause/skip) | ✅ | ❌ |
| Narration queue | ✅ | ❌ |
| Voice configuration | ✅ | ❌ |
| Audio caching | ✅ | ❌ |
| Background audio | ✅ | ❌ |

#### Phase 5: Additional Features (iOS Complete)

| Feature | iOS | Android |
|---------|-----|---------|
| Offline tour downloads | ✅ | ❌ |
| Cached audio files | ✅ | ❌ |
| Network connectivity monitoring | ✅ | ❌ |
| Community tour sharing | ✅ | ❌ |
| Tour ratings & reviews | ✅ | ❌ |
| Weather integration | ✅ | 🚧 (API ready) |
| News integration | ✅ | 🚧 (API ready) |
| Image caching | ✅ | 🚧 (Coil ready) |
| CarPlay support | ✅ | ❌ (Android Auto planned) |

---

## Implementation Roadmap

### Sprint 1: Domain Layer Foundation (Week 1-2)

**Goal:** Core business logic and use cases

**Tasks:**
1. Create `domain` module structure
2. Implement `AudioTourManager`
   - Narration state management
   - POI session tracking
   - Playback state (idle, preparing, playing, paused)
3. Implement `ProximityMonitor`
   - Distance/ETA calculations
   - Phase triggers (approaching, detailed, arrival)
   - Passed POI detection
4. Implement use cases:
   - `GetPOIsNearbyUseCase`
   - `CreateTourUseCase`
   - `GenerateNarrationUseCase`
   - `MonitorProximityUseCase`
5. Create `LocationService`
   - FusedLocationProviderClient integration
   - Location permission handling
   - Continuous location updates
6. Unit tests for all domain logic

**Deliverables:** ~15 Kotlin files, ~3,000 lines

---

### Sprint 2: Location & Map Integration (Week 3)

**Goal:** Location services and map display

**Tasks:**
1. Implement `LocationManager` wrapper
2. Request location permissions (runtime)
3. Integrate Google Maps Compose
4. Create `MapView` composable
5. Display POIs on map with markers
6. Current location tracking
7. Map camera positioning
8. POI clustering for performance
9. Unit tests for location logic

**Deliverables:** ~8 Kotlin files, ~2,000 lines

---

### Sprint 3: Audio Playback (Week 4)

**Goal:** Text-to-speech and audio playback

**Tasks:**
1. Implement `AudioPlaybackService`
   - Android TTS integration
   - MediaPlayer for pre-recorded audio
   - Playback state management
2. Implement `TTSService`
   - Text-to-speech synthesis
   - Voice configuration (pitch, speed)
   - Multiple language support
3. Create `AudioCacheManager`
   - Save synthesized audio to disk
   - Retrieve cached audio
   - Cache expiration
4. Background audio support
   - Foreground service
   - Media session controls
   - Notification player
5. Unit tests for audio services

**Deliverables:** ~10 Kotlin files, ~2,500 lines

---

### Sprint 4: ViewModels & State Management (Week 5)

**Goal:** Reactive state management with Flow

**Tasks:**
1. Create `DiscoverViewModel`
   - POI search state
   - Filter state
   - Loading/error states
2. Create `TourViewModel`
   - Active tour state
   - Session management
   - Navigation state
3. Create `AudioTourViewModel`
   - Playback state
   - Narration queue
   - Proximity updates
4. Create `OnboardingViewModel`
   - User registration flow
   - Vehicle setup
   - Interest selection
5. Create `ProfileViewModel`
   - User settings
   - Saved tours
   - Offline downloads
6. Implement `AppState` (global state)
7. StateFlow/SharedFlow for reactive updates
8. Unit tests with Turbine

**Deliverables:** ~8 Kotlin files, ~2,000 lines

---

### Sprint 5: Compose UI Screens - Part 1 (Week 6)

**Goal:** Core screens (Onboarding, Discover, POI Detail)

**Tasks:**
1. Implement `OnboardingScreen`
   - Welcome page
   - User info collection
   - Vehicle selection
   - Interest selection (multi-select chips)
2. Implement `DiscoverScreen`
   - POI search bar
   - Category filters (horizontal scroll)
   - POI list with cards
   - Map toggle
   - Loading states
3. Implement `POIDetailScreen`
   - Header image carousel
   - POI information
   - "Add to Tour" button
   - Weather widget
   - News articles
4. Create reusable components:
   - `POICard`
   - `CategoryChip`
   - `RatingBar`
   - `DistanceIndicator`

**Deliverables:** ~12 Kotlin files, ~3,000 lines

---

### Sprint 6: Compose UI Screens - Part 2 (Week 7)

**Goal:** Tour screens and active tour

**Tasks:**
1. Implement `TourScreen`
   - Tour POI list
   - Route map view
   - Total distance/duration
   - Start tour button
2. Implement `ActiveTourScreen`
   - Full-screen map
   - Current location marker
   - Next POI highlight
   - Audio controls (bottom sheet)
   - Progress indicator
3. Implement `AudioTourView`
   - Playback controls
   - Current narration text
   - Next POI preview
   - Skip/replay buttons
4. Implement `ToursListScreen`
   - Saved tours
   - Tour history
   - Create new tour
5. Create components:
   - `TourCard`
   - `AudioControls`
   - `ProgressIndicator`

**Deliverables:** ~10 Kotlin files, ~2,500 lines

---

### Sprint 7: Profile & Settings (Week 8)

**Goal:** User profile and app settings

**Tasks:**
1. Implement `ProfileScreen`
   - User info display
   - Vehicles list
   - Saved tours
   - Offline downloads
   - Settings button
2. Implement `UserPreferencesScreen`
   - Theme toggle (dark/light)
   - Temperature unit
   - Voice settings
   - Notification preferences
   - Data & privacy
3. Implement `VehicleManagerScreen`
   - Vehicle list
   - Add/edit vehicle
   - Active vehicle indicator
4. Implement `OfflineDownloadsScreen`
   - Downloaded tours
   - Download progress
   - Storage usage
5. Create components:
   - `VehicleCard`
   - `SettingRow`
   - `SwitchPreference`

**Deliverables:** ~8 Kotlin files, ~2,000 lines

---

### Sprint 8: Polish & Testing (Week 9-10)

**Goal:** Bug fixes, performance, and integration tests

**Tasks:**
1. Integration testing
   - End-to-end flows
   - Repository integration
   - Location services
   - Audio playback
2. UI testing with Compose Test
   - Screen navigation
   - User interactions
   - State updates
3. Performance optimization
   - Map rendering
   - POI list scrolling
   - Image loading
   - Audio caching
4. Accessibility
   - Content descriptions
   - TalkBack support
   - Contrast ratios
5. Error handling
   - Network failures
   - Location unavailable
   - Permission denied
6. Loading states
   - Shimmer effects
   - Skeleton screens
7. Edge cases
   - No internet
   - Low battery
   - Background mode

**Deliverables:** ~15 test files, bug fixes, polish

---

## Files to Create

### Domain Module (~15 files)

```
domain/src/main/java/com/airoadtrip/domain/
├── usecase/
│   ├── GetPOIsNearbyUseCase.kt
│   ├── CreateTourUseCase.kt
│   ├── GenerateNarrationUseCase.kt
│   ├── MonitorProximityUseCase.kt
│   ├── CalculateRangeUseCase.kt
│   └── OptimizeRouteUseCase.kt
├── manager/
│   ├── AudioTourManager.kt
│   ├── ProximityMonitor.kt
│   ├── NarrationQueueManager.kt
│   ├── RangeEstimator.kt
│   └── TourPlanner.kt
└── service/
    ├── LocationService.kt
    ├── AudioPlaybackService.kt
    ├── TTSService.kt
    ├── NavigationService.kt
    └── WeatherService.kt
```

### App Module - ViewModels (~8 files)

```
app/src/main/java/com/airoadtrip/app/ui/viewmodel/
├── DiscoverViewModel.kt
├── POIDetailViewModel.kt
├── TourViewModel.kt
├── AudioTourViewModel.kt
├── OnboardingViewModel.kt
├── ProfileViewModel.kt
├── ToursListViewModel.kt
└── AppState.kt
```

### App Module - Screens (~20 files)

```
app/src/main/java/com/airoadtrip/app/ui/screen/
├── onboarding/
│   ├── OnboardingScreen.kt
│   ├── WelcomeScreen.kt
│   ├── UserInfoScreen.kt
│   ├── VehicleSelectionScreen.kt
│   └── InterestSelectionScreen.kt
├── discover/
│   ├── DiscoverScreen.kt
│   ├── POIDetailScreen.kt
│   └── MapScreen.kt
├── tour/
│   ├── TourScreen.kt
│   ├── ActiveTourScreen.kt
│   ├── AudioTourScreen.kt
│   ├── ToursListScreen.kt
│   └── TourHistoryScreen.kt
└── profile/
    ├── ProfileScreen.kt
    ├── UserPreferencesScreen.kt
    ├── VehicleManagerScreen.kt
    └── OfflineDownloadsScreen.kt
```

### App Module - Components (~15 files)

```
app/src/main/java/com/airoadtrip/app/ui/component/
├── POICard.kt
├── TourCard.kt
├── VehicleCard.kt
├── CategoryChip.kt
├── FilterBar.kt
├── MapView.kt
├── AudioControls.kt
├── RatingBar.kt
├── DistanceIndicator.kt
├── ProgressIndicator.kt
├── LoadingShimmer.kt
├── ErrorView.kt
├── EmptyState.kt
├── SettingRow.kt
└── SwitchPreference.kt
```

---

## Total Implementation Estimate

| Category | Files | Lines of Code | Weeks |
|----------|-------|---------------|-------|
| Domain Layer | 15 | 3,000 | 2 |
| Location & Maps | 8 | 2,000 | 1 |
| Audio Services | 10 | 2,500 | 1 |
| ViewModels | 8 | 2,000 | 1 |
| Compose Screens | 20 | 5,500 | 2 |
| UI Components | 15 | 2,500 | 1 |
| Testing & Polish | 15 | 2,000 | 2 |
| **Total** | **91** | **19,500** | **10** |

---

## Dependencies to Add

### Domain Module

```kotlin
// Location
implementation("com.google.android.gms:play-services-location:21.0.1")

// Coroutines
implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3")
```

### App Module

```kotlin
// Maps
implementation("com.google.maps.android:maps-compose:4.3.0")
implementation("com.google.android.gms:play-services-maps:18.2.0")

// Media
implementation("androidx.media:media:1.7.0")

// Permissions
implementation("com.google.accompanist:accompanist-permissions:0.32.0")

// Navigation
implementation("androidx.navigation:navigation-compose:2.7.5")
implementation("androidx.hilt:hilt-navigation-compose:1.1.0")

// Testing
testImplementation("app.cash.turbine:turbine:1.0.0")
androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.5.4")
```

---

## Critical Path Items (P0)

These features are absolutely required for a functional app:

1. **AudioTourManager** - Core tour orchestration
2. **ProximityMonitor** - Location-based triggers
3. **LocationService** - GPS tracking
4. **AudioPlaybackService** - TTS and playback
5. **DiscoverViewModel** - POI search
6. **TourViewModel** - Tour management
7. **DiscoverScreen** - POI discovery UI
8. **ActiveTourScreen** - Main tour UI

**Estimate:** 4-5 weeks for P0 features only

---

## Success Criteria

Android app reaches iOS parity when:

- ✅ All 91 implementation files created
- ✅ All domain logic implemented and tested
- ✅ Location services working with permissions
- ✅ Audio playback functional (TTS + controls)
- ✅ All 20 screens implemented
- ✅ Map integration complete
- ✅ Proximity-based narration triggers working
- ✅ Tour creation and playback functional
- ✅ Offline support implemented
- ✅ All unit tests passing
- ✅ Integration tests passing
- ✅ Build succeeds with zero errors/warnings
- ✅ App runs smoothly on device
- ✅ Feature parity checklist 100% complete

---

## Next Steps

1. ✅ **Data layer complete** (already done)
2. ⏭️ **Create domain module** (start here)
3. Implement AudioTourManager
4. Implement ProximityMonitor
5. Add location services
6. Build ViewModels
7. Create Compose screens
8. Integrate maps
9. Add audio playback
10. Test and polish

**Ready to start Sprint 1: Domain Layer Foundation**
