# AI Road Trip Tours - Android

Android app for AI Road Trip Tours, built with Kotlin and Jetpack Compose. It finds points of interest (POIs) near you or along a route, builds tours, and narrates each stop automatically as you drive toward it.

> Status as of 2026-10-31. This README replaces the status sections of `ROADMAP.md`, `ANDROID_FEATURE_PARITY.md` and the sprint docs, which describe earlier states of the code.

## Status

### Working end to end

| Area | What it does |
|---|---|
| Onboarding | First-run flow; completion stored in DataStore |
| Discover | GPS or typed location (free on-device geocoder), category filters, search, sort. POIs from Google Places and Wikipedia |
| POI detail | Info and image. The description is filled in on first view from the POI's cached narration |
| Tours | Create, save, reorder (nearest neighbour), route to a destination with POIs along the way |
| Tour introduction | Spoken welcome plus a teaser for every stop, with map zoom |
| **Driving narration** | Proximity-triggered narration: a **teaser** about 5 minutes out, the **full narration** about 2 minutes out (with "Tell me more" and "No thanks"), and an **arrival prompt** on site. Driven by GPS every 5 s from a foreground service, with geofences as a backup |
| Audio Tour ("Listen Now") | Plays every stop's narration in order without driving. Opened from Tour Details |
| My Tours | **Saved** tours, plus **History**: every tour actually driven, marked completed or stopped early, with stops narrated, distance, duration and the API cost of that run |
| My Vehicles | Add, edit and delete EVs, and choose the active vehicle |
| Offline Downloads | Caches narration text and images for a saved tour so it runs without signal |
| Settings, Interests, AI diagnostics | Working |
| Admin cost analytics | Spend by group, service, operation, POI, tour run and day, plus cache savings and a CSV export (admin profiles only) |

### Partially implemented

- **Android Auto**: the main menu works. The tour and discover screens show "Coming Soon".
- **Route adherence**: an "off route" warning shows during a tour. Re-routing is manual, because each Directions call costs money.
- **Offline maps**: map tiles are not downloaded. The offline package covers narration and images only.
- **Settings**: narrator style, speech rate and proximity radius are saved, but narration doesn't use them yet.

### Not implemented

- Marketplace, community facts and voting, collaborative tours, invitations, photo capture and the creator dashboard. These screens exist but aren't in navigation, and they need a backend.
- Range calculator, tour statistics, rate and share tour, weather view, voice commands.
- Backend or cloud sync. Every cache is per device, so two users touring the same POI each pay for it once.

### Known limitations

- The active tour is held in memory. If Android kills the app mid-drive, the restarted service has no tour and you need to start it again.
- Narration isn't personalized by user interests. That is deliberate: one narration per POI is shared by every user and tour (see Cost control).

## Setup

1. Copy `gradle.properties.example` to `gradle.properties` and fill in at least `GOOGLE_PLACES_API_KEY` and `XAI_API_KEY`. `OPENAI_API_KEY` is needed only if you switch providers in `ServiceProviderConfig`.
2. Open the project in Android Studio (JDK 17, SDK 34, min SDK 29).
3. Run with `./gradlew installDebug`.

> **Security:** a Google API key was committed to this repository (Kotlin sources, several docs, and the iOS `.xcscheme`). It has been removed from the Android code and docs but remains in git history. **Rotate it** in Google Cloud Console and restrict the new key to the Android app's package and SHA-1.

## Architecture

```
app/     Compose UI, ViewModels, navigation, foreground services, Android Auto
domain/  Use cases, AudioTourManager (narration engine), CachedNarrationService, interfaces
data/    Room, Retrofit APIs, AI and TTS providers, repositories, usage ledger
core/    Shared models (POI, Tour, POINarration, ApiUsageEvent, pricing)
```

How a drive works:

1. **TourAudioService** (foreground) reads GPS every 5 s and forwards it, along with geofence events, to **AudioTourManagerImpl**.
2. **NarrationPlanner** (pure logic, unit tested) decides per POI: teaser, detail, arrival or passed.
3. **CachedNarrationService** supplies the text. Narrations for the whole tour are prefetched when the tour starts.
4. **AndroidTTSService** speaks it. It is the single, free, on-device engine used by the whole app.
5. The run is recorded in `tour_runs` when the tour completes or is stopped. All spend during the run is tagged with its ID.

## Cost control

### Where the money goes

| Service | Price (list) | When it's paid |
|---|---|---|
| Google Places Nearby Search | $0.032 per request | One per category per new ~1 km area, then cached for 30 days |
| Google Place Photo | $0.007 per photo | First load of each photo URL, then served from the 250 MB disk cache |
| Google Directions | $0.005 ($0.010 with waypoints) | Once per tour leg, cached for 10 minutes |
| xAI `grok-4` | $3 / $15 per 1M tokens in/out | **One call per POI, ever** (narration), plus one per new tour introduction |
| Geocoding, TTS, Maps SDK | $0 | On-device geocoder and TTS; native map loads are free |

Prices live in `core/.../AIModelPricing.kt` and `APIServicePricing.kt`. They were last checked in 2025-07; re-check them against the provider pricing pages when a bill doesn't match.

### Caching and reuse

| Layer | Key | Lifetime | Saves |
|---|---|---|---|
| POI narration (`poi_narrations`) | POI ID | Until an inaccuracy report or new verified facts (at most daily) | All AI narration after the first. Reused by intro, drive, Listen Now, offline and POI detail |
| AI prompt cache (`api_response_cache`) | Hash of model + prompt + max tokens | 30 days | Repeated tour introductions and any identical prompt |
| Places search cache (`api_response_cache` + `pois`) | ~1 km cell, radius, category | 30 days (Google's caching limit) | Re-searching an area or adding one category |
| Directions | Rounded start and end, mode | 10 minutes | Re-entering the tour screen or retrying |
| Images (Coil disk cache) | URL | Until evicted (250 MB) | Repeat Place Photo loads |
| In-flight dedup | POI ID | During generation | The intro and prefetch never generate the same POI twice |

Cost-related changes in this round:

- Search results are no longer sent through AI enrichment. That used to be one AI call per POI per search.
- Two narrations that were generated and then discarded are gone: the tour summary on first selection, and the per-POI detail at tour start.
- Combining summary and detail into one AI call halved narration calls.
- Popular narrations no longer regenerate every 24 hours.
- Discover no longer runs a `NetworkOnly` Places search on every launch.
- Offline downloads no longer pay for Google Cloud TTS clips that nothing played.
- Optional AI work (description enrichment) stops once that day's AI spend passes `CostLimits.DAILY_OPTIONAL_AI_BUDGET_USD`.

### Tracking and reports

Every external call and every cache hit is one row in the `api_usage_events` ledger. Each row records the service, operation, cost, tokens, model, POI, tour, tour run, whether it was a cache hit, and the cost that hit avoided.

- **Google and free APIs** are recorded by `UsageTrackingInterceptor` on the shared OkHttp client and on Coil's image client.
- **AI calls** are recorded by `AICompletionCache` with real token counts from the response.
- **Cache hits** are recorded by each cache with `savedUsd`.

**Profile → Cost Analytics (Admin)** shows spend by group, service and operation, the most expensive POIs, cost per tour run, daily spend, and cache hit rate and savings, for any date range. **Export** writes a CSV containing those breakdowns plus every raw ledger row, at full precision, for pivot tables.

Questions the ledger can answer:

- Which features cost the most? Group by `operation`.
- What does one drive cost? Group by `tour_run_id`.
- Is the cache working? Compare `cache_hit` rows and `saved_usd` against `cost_usd`.
- Are we near free-tier quotas (Yelp 5,000/day, News 100/day)? Count rows per service per day.

### Next cost levers (not done)

1. **Cheaper model for narration.** `XAIService.MODEL` is `grok-4`. A smaller model (e.g. `grok-3-mini`) costs about 10x less per token. Compare narration quality first.
2. **Shared server-side cache.** Narrations and Places results are cached per device. A backend cache, as in `ProjectRequirements/05_SERVER_ARCHITECTURE.md`, would make each POI cost once for all users.
3. **Places API (New) with field masks.** Requesting only the fields we display moves searches to cheaper SKUs.
4. **Fewer category searches.** Each selected category is a separate $0.032 search per area. Merging categories into fewer queries cuts this directly.

## Testing

```bash
./gradlew test
```

New and updated tests: `NarrationPlannerTest`, `CachedNarrationServiceTest` and `AudioPlaybackManagerTest` (domain); `ApiPriceBookTest`, `XAIServiceTest` and `POIRepositoryTest` (data).

### Screen tests

`MainScreensTest` opens the main screens on an emulator: onboarding, Discover, Profile and the screens it links to, My Vehicles, Settings and Route Tour. Start an emulator, then:

```bash
bash run-screen-tests.sh
```

- No API keys are needed. The script turns the emulator's network off, so no test can call a paid API, and turns it back on afterwards.
- The tests clear the app's data, so the script only runs on an emulator, never on a phone.
- CI runs them on every change (`screen-tests` in `.github/workflows/android-ci.yml`).
- They don't cover real search results, maps, narration, audio or a moving GPS position.

## Documentation

- `../ProjectRequirements/`: product requirements and target architecture
- `../COST_REDUCTION_PLAN.md`, `../NARRATION_CACHING_IMPLEMENTATION.md`: design background for the cost work above
- `PROVIDER_ARCHITECTURE.md`: switching AI and TTS providers
