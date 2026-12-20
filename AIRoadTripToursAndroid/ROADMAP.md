> **Historical snapshot.** Kept for reference only, so it may not describe the current code. For current state see [HANDOFF.md](../docs/handoff/HANDOFF.md), and for which docs are current see [CONTEXT.md](../docs/handoff/CONTEXT.md).

# Android Implementation Roadmap

## Executive Summary

The Android app is currently **26% complete** with the data layer fully implemented. To reach iOS feature parity, you need to implement:

- **Domain layer:** Business logic, use cases, services (0% complete)
- **Presentation layer:** ViewModels and Compose UI (5% complete)

**Total remaining work:** ~91 files, ~19,500 lines of code, ~10 weeks

---

## What's Complete ✅

### Data Layer (100%)

- ✅ Repository pattern (POI, Tour, UserProfile)
- ✅ API services (Wikipedia, Google Places, Open-Meteo, News)
- ✅ Three-tier caching (Memory → Disk → Network)
- ✅ Room database with DAOs
- ✅ DataStore preferences
- ✅ Multi-source API fallback
- ✅ Hilt dependency injection
- ✅ Unit tests with MockK

**Files:** 27 Kotlin files, ~2,500 lines
**Quality:** Production-ready with comprehensive tests

---

## What's Needed ❌

### 1. Domain Layer (Sprint 1-3: Weeks 1-4)

**Core Components:**
- AudioTourManager - Tour orchestration and narration flow
- ProximityMonitor - Location-based trigger logic
- RangeEstimator - EV battery range calculations
- TourPlanner - Route optimization
- NarrationQueueManager - Audio queue management

**Use Cases:**
- GetPOIsNearbyUseCase
- CreateTourUseCase
- GenerateNarrationUseCase
- MonitorProximityUseCase
- CalculateRangeUseCase

**Services:**
- LocationService - GPS tracking (FusedLocationProvider)
- AudioPlaybackService - TTS and media playback
- TTSService - Text-to-speech synthesis
- NavigationService - Route calculation

**Estimate:** 15 files, ~3,000 lines, 2 weeks

### 2. Location & Maps (Sprint 2: Week 3)

**Features:**
- FusedLocationProviderClient integration
- Runtime permission handling
- Google Maps Compose integration
- POI markers on map
- Current location tracking
- Camera positioning
- POI clustering

**Estimate:** 8 files, ~2,000 lines, 1 week

### 3. Audio Playback (Sprint 3: Week 4)

**Features:**
- Android TTS integration
- MediaPlayer/ExoPlayer
- Audio caching
- Background audio (foreground service)
- Media session controls
- Notification player

**Estimate:** 10 files, ~2,500 lines, 1 week

### 4. ViewModels (Sprint 4: Week 5)

**Required ViewModels:**
- DiscoverViewModel - POI search and filtering
- TourViewModel - Tour management
- AudioTourViewModel - Playback state
- OnboardingViewModel - User registration
- ProfileViewModel - Settings and downloads

**Features:**
- StateFlow/SharedFlow for reactive updates
- Loading/error state management
- Proper lifecycle handling

**Estimate:** 8 files, ~2,000 lines, 1 week

### 5. Compose UI Screens (Sprint 5-7: Weeks 6-8)

**Core Screens:**
- OnboardingScreen (welcome, user info, vehicle, interests)
- DiscoverScreen (POI search, filters, map)
- POIDetailScreen (images, info, weather)
- TourScreen (POI list, route map)
- ActiveTourScreen (full-screen map, audio controls)
- AudioTourView (playback controls, narration text)
- ToursListScreen (saved tours, history)
- ProfileScreen (user info, vehicles, downloads)

**UI Components:**
- POICard, TourCard, VehicleCard
- CategoryChip, FilterBar
- MapView, AudioControls
- RatingBar, DistanceIndicator
- LoadingShimmer, ErrorView

**Estimate:** 35 files, ~8,000 lines, 3 weeks

### 6. Testing & Polish (Sprint 8: Weeks 9-10)

**Tasks:**
- Integration tests (end-to-end flows)
- UI tests with Compose Test
- Performance optimization
- Accessibility (TalkBack, contrast)
- Error handling
- Edge cases (no internet, permissions, etc.)

**Estimate:** 15 files, ~2,000 lines, 2 weeks

---

## Implementation Sprints

### Sprint 1: Domain Foundation (Week 1-2) - START HERE

**Goal:** Core business logic

**Tasks:**
1. Create `domain` module
2. Implement `AudioTourManager`
3. Implement `ProximityMonitor`
4. Implement use cases
5. Create `LocationService`
6. Unit tests

**Deliverables:** 15 files, ~3,000 lines

### Sprint 2: Location & Maps (Week 3)

**Goal:** GPS and map display

**Tasks:**
1. Location permissions
2. Google Maps Compose
3. POI markers
4. Current location
5. Camera controls

**Deliverables:** 8 files, ~2,000 lines

### Sprint 3: Audio (Week 4)

**Goal:** Text-to-speech and playback

**Tasks:**
1. Android TTS
2. Audio caching
3. Background service
4. Media controls

**Deliverables:** 10 files, ~2,500 lines

### Sprint 4: ViewModels (Week 5)

**Goal:** Reactive state management

**Tasks:**
1. Create all ViewModels
2. StateFlow integration
3. Repository wiring
4. Unit tests

**Deliverables:** 8 files, ~2,000 lines

### Sprint 5: UI Part 1 (Week 6)

**Goal:** Onboarding, Discover, POI Detail

**Tasks:**
1. OnboardingScreen
2. DiscoverScreen
3. POIDetailScreen
4. Reusable components

**Deliverables:** 12 files, ~3,000 lines

### Sprint 6: UI Part 2 (Week 7)

**Goal:** Tour screens

**Tasks:**
1. TourScreen
2. ActiveTourScreen
3. AudioTourView
4. ToursListScreen

**Deliverables:** 10 files, ~2,500 lines

### Sprint 7: Profile & Settings (Week 8)

**Goal:** User management

**Tasks:**
1. ProfileScreen
2. UserPreferencesScreen
3. VehicleManagerScreen
4. OfflineDownloadsScreen

**Deliverables:** 8 files, ~2,000 lines

### Sprint 8: Polish (Week 9-10)

**Goal:** Testing and refinement

**Tasks:**
1. Integration tests
2. UI tests
3. Performance
4. Accessibility
5. Bug fixes

**Deliverables:** 15 files, polish

---

## Critical Path (Minimum Viable Product)

To get a functional app quickly, focus on P0 items:

**Week 1-2: Domain Layer**
- AudioTourManager
- ProximityMonitor
- LocationService
- GetPOIsNearbyUseCase
- GenerateNarrationUseCase

**Week 3: Location & Audio**
- Location permissions
- Google Maps
- AudioPlaybackService (basic TTS)

**Week 4-5: Core UI**
- DiscoverViewModel
- TourViewModel
- DiscoverScreen
- ActiveTourScreen

**Result:** Working POI discovery + basic audio tour (4-5 weeks)

---

## Dependencies to Add

### Domain Module

```gradle
dependencies {
    // Location
    implementation("com.google.android.gms:play-services-location:21.0.1")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3")
}
```

### App Module

```gradle
dependencies {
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
}
```

---

## Key Architectural Decisions

### 1. Use Compose for All UI

- **Why:** Modern, declarative, reactive
- **Benefit:** Faster development, better state management
- **Learning curve:** Medium (if unfamiliar)

### 2. Clean Architecture (MVVM + Use Cases)

- **Layers:** Presentation → Domain → Data
- **Benefit:** Testable, maintainable, scalable
- **Pattern:** ViewModels call use cases, use cases call repositories

### 3. Hilt for Dependency Injection

- **Why:** Official Android DI, compile-time safety
- **Benefit:** Easy testing, clear dependencies
- **Already configured:** Data layer modules ready

### 4. StateFlow for Reactive State

- **Why:** Official Kotlin coroutines, lifecycle-aware
- **Benefit:** Automatic UI updates, backpressure handling
- **Pattern:** ViewModels expose `StateFlow<UiState>`

### 5. Google Maps Compose

- **Why:** Native Compose integration
- **Benefit:** Easier map + UI composition
- **Alternative:** MapView in AndroidView (legacy)

### 6. Android TTS (Not Cloud TTS)

- **Why:** Offline support, no API costs, low latency
- **Benefit:** Works without internet
- **Limitation:** Voice quality lower than cloud TTS
- **Future:** Add cloud TTS as premium feature

---

## iOS vs Android Equivalents

| iOS | Android | Notes |
|-----|---------|-------|
| SwiftUI | Jetpack Compose | Declarative UI |
| Combine | Flow | Reactive streams |
| @Observable | StateFlow | State management |
| CoreLocation | FusedLocationProvider | GPS |
| AVFoundation | MediaPlayer | Audio |
| AVSpeechSynthesizer | TextToSpeech | TTS |
| MapKit | Google Maps | Maps |
| CloudKit | Firebase (optional) | Backend |
| UserDefaults | DataStore | Preferences |
| Core Data | Room | Database |

---

## Success Metrics

Android app reaches parity when:

- ✅ All 91 files created
- ✅ All domain logic tested
- ✅ Location services working
- ✅ Audio playback functional
- ✅ All screens implemented
- ✅ Proximity triggers working
- ✅ Tour creation functional
- ✅ Offline support ready
- ✅ Tests passing (unit + integration)
- ✅ Build succeeds (zero errors)
- ✅ App runs on device

**Target:** 100% feature parity in 10 weeks

---

## Documentation Files

Created comprehensive guides:

1. **ANDROID_FEATURE_PARITY.md** - Full checklist with all features
2. **DATA_LAYER_SUMMARY.md** - Complete data layer docs
3. **WEATHER_API_CONFIG.md** - Open-Meteo setup
4. **API_UPDATES.md** - Yelp/weather API changes
5. **README.md** - Project overview

---

## Next Actions

### Immediate (This Week)

1. **Read ANDROID_FEATURE_PARITY.md** - Understand full scope
2. **Review domain layer requirements** - Understand business logic
3. **Study iOS AudioTourManager** - Core tour orchestration
4. **Study iOS ProximityMonitor** - Location trigger logic

### Short-term (Next 2 Weeks)

1. **Create domain module** - Add to settings.gradle.kts
2. **Implement AudioTourManager** - Port from iOS
3. **Implement ProximityMonitor** - Port from iOS
4. **Add LocationService** - FusedLocationProvider
5. **Create use cases** - Business logic layer
6. **Write unit tests** - Verify domain logic

### Medium-term (Weeks 3-5)

1. **Add location services** - GPS + permissions
2. **Integrate Google Maps** - Compose maps
3. **Implement audio services** - TTS + playback
4. **Create ViewModels** - State management
5. **Build core screens** - Discover, Tour, Audio

### Long-term (Weeks 6-10)

1. **Complete all screens** - Full UI implementation
2. **Add polish** - Loading states, errors, empty states
3. **Integration tests** - End-to-end flows
4. **Performance tuning** - Map, list, audio optimization
5. **Accessibility** - TalkBack, contrast, descriptions

---

## Recommended Approach

### Option 1: Full Feature Parity (10 weeks)

**Pros:**
- Complete iOS equivalent
- All features working
- Production-ready

**Cons:**
- Longer timeline
- More code to maintain

**Best for:** Production launch

### Option 2: MVP First (4-5 weeks)

**Pros:**
- Working app faster
- Validate on Android
- Iterate based on feedback

**Cons:**
- Missing features
- Additional sprints needed later

**Best for:** Quick validation, beta testing

### Option 3: Hybrid (6-7 weeks)

**Pros:**
- Core features complete
- Some polish
- Room to add more

**Cons:**
- May feel incomplete
- Partial feature set

**Best for:** Phased rollout

---

## Risk Factors

### Technical Risks

1. **Location permissions** - User may deny, need graceful handling
2. **Audio playback** - Background service complexity
3. **Map performance** - Many markers can slow down
4. **TTS quality** - Android voices vary by device
5. **Battery drain** - Continuous GPS + audio

### Mitigation Strategies

1. **Permissions** - Clear explanations, fallback modes
2. **Audio** - Test on multiple devices, cache aggressively
3. **Maps** - Use clustering, limit visible markers
4. **TTS** - Let users choose voices, add cloud TTS option
5. **Battery** - Optimize location updates, sleep when idle

---

## Resources

### Documentation

- [Jetpack Compose](https://developer.android.com/jetpack/compose)
- [Maps Compose](https://github.com/googlemaps/android-maps-compose)
- [Location Services](https://developers.google.com/android/guides/setup)
- [Media Playback](https://developer.android.com/guide/topics/media)
- [Text-to-Speech](https://developer.android.com/reference/android/speech/tts/TextToSpeech)

### Tools

- Android Studio Hedgehog or newer
- Gradle 8.2+
- Kotlin 1.9.20+
- Minimum SDK 26 (Android 8.0)
- Target SDK 34 (Android 14)

---

## Questions to Consider

Before starting implementation:

1. **Timeline priority?** MVP fast vs full parity?
2. **Platform focus?** Android first, or parallel iOS updates?
3. **Testing strategy?** Unit tests only, or UI tests too?
4. **Offline-first?** How important is offline functionality?
5. **Voice quality?** Native TTS, cloud TTS, or both?
6. **Maps provider?** Google Maps only, or support others?
7. **Backend?** Firebase, custom API, or local-only?
8. **Distribution?** Google Play, direct APK, or both?

---

## Conclusion

The Android app has a solid foundation with the data layer complete (26% done). To reach iOS parity, you need ~10 weeks of focused development across:

- **Domain layer** (business logic)
- **Presentation layer** (ViewModels + Compose UI)
- **Services** (location, audio, navigation)

The roadmap is clear, the architecture is defined, and the dependencies are documented. You're ready to start **Sprint 1: Domain Layer Foundation**.

**Recommended first step:** Create the domain module and implement AudioTourManager (the core tour orchestration logic).
