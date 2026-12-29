# Project context

Durable facts about AI Road Trip Tours for any contributor or AI model. Update this file when architecture, services, platform status or the status of a doc changes. Current state goes in [STATE.md](../STATE.md) and history in [devlog/](../devlog/), not here.

*Last verified against the code: 2026-12-20 at master `1bf1c88` (last code change 2026-06-08).*

## Product in one paragraph

AI Road Trip Tours is a mobile app for road trippers and Sunday drivers. It plans a tour from your interests and location, finds points of interest (POIs) along the route and narrates each one with AI-generated audio as you approach. It also covers EV range safety, offline tour packages, CarPlay/Android Auto and community features (shared tours, user-contributed facts, photos and a tour marketplace). It is owned by Antoine Victor (GitHub `ProDataMan`). Status: **pre-release prototype.** Nothing has been published to the App Store or Play Store, and **there is no backend server**, so all community and marketplace data lives on the device.

## Repository map

| Path | What it is |
|---|---|
| `Package.swift`, `Sources/`, `Tests/` | Swift package (Swift tools 6.2, iOS 17 / macOS 14, strict concurrency). This is the iOS reference implementation. |
| `Sources/AIRoadTripToursCore/DriveBy` | Drive A→B: `RoutePolyline` (projection onto the route, left/right, distance along), `RoadsideVisibility`, `POIKey` (stable place identity across searches), `DriveByTourPlanner`, `StandardPOINarration` plus `FileStandardNarrationStore` (saved stories), `DriveByNarrationComposer` (intro / story / community / outro), `DriveByScheduler`. |
| `Sources/AIRoadTripToursCore` | Domain models and logic: users, EVs, range estimation, POIs, tour planning, narration, cost-tracking and pricing models, marketplace and social models. |
| `Sources/AIRoadTripToursServices` | Platform services (37 files): location, geofencing, proximity, navigation, route optimisation and adherence, MapKit POI search, Wikipedia/Commons, Yelp, weather, news, xAI Grok narration, Google Cloud TTS and AVSpeech, narration and audio caching, offline packages, marketplace and community repositories (local files). |
| `Sources/AIRoadTripToursServices/RouteCorridorPOIService.swift`, `StandardNarrationProvider.swift` | Drive A→B services: route, MapKit POIs, Wikipedia geosearch landmarks (`WikipediaLandmarkClassifier`); get-or-write-and-save stories. |
| `Sources/AIRoadTripToursApp` | SwiftUI app library (50 files): eight tabs, with **Drive** (`DriveTourView`, `DriveTourSession`) listed first (Discover, Community, Audio Tour, History, Tours, Range, Profile), onboarding, CarPlay scene delegate, admin cost analytics and more. |
| `Sources/AIRoadTripToursDemo` | CLI demo (`swift run AIRoadTripToursDemo`). |
| `Tests/` | Swift Testing suites: Core (7 files) and Services (1 small file). About 114 `@Test` cases. `Tests/AIRoadTripToursTests` is an orphan and is not declared in Package.swift. |
| `AIRoadTripToursIOSApp/`, `AIRoadTripToursIOSApp.xcodeproj`, `project.yml` | Thin Xcode app shell (`AIRoadTripToursIOSAppApp.swift`) that links the `AIRoadTripToursApp` product. `project.yml` is an XcodeGen spec. |
| `AIRoadTripToursAndroid/` | Kotlin/Jetpack Compose app with Hilt, Room, Retrofit and Coil, in modules `app`, `core`, `data` and `domain`. About 193 Kotlin files and 8 unit-test files. It includes an Android Auto (`auto/`) skeleton. compileSdk/targetSdk 34, minSdk 29. |
| `ProjectRequirements/01–06` | Requirements and architecture specs: overview, features, API integrations, architecture, server (planned) and Android. |
| `Scripts/` | `resume.sh` (start-of-session status), `secret-scan.sh` and `copy-env-file.sh` (meant as an Xcode build phase but **not wired into the project**). |
| `Server/` | **Central API**: a small Vapor 4 service (Fluent; Postgres in Azure, SQLite locally and in tests). Shared users, tokens and XP ledger; `/roadtrip/v1` stories (shared cache, AI written on the server under a daily cap) and community details (review → moderator verify → narrated). Rules in `Sources/CentralCore`. Static console at `/`. See Server/README.md for cost and deployment. |
| `AGENTS.md`, `STATE.md`, `devlog/`, `skills/` | Cross-model handoff: rules, current state and claims, session history, procedures. |

## External services and keys

| Service | Platform | Purpose | Key location |
|---|---|---|---|
| xAI Grok (`grok-4`) | iOS, Android | Narration and POI description generation | `.env` `XAI_API_KEY` / gradle `XAI_API_KEY` |
| OpenAI | Android | Alternative narration provider | gradle `OPENAI_API_KEY` |
| Google Places | iOS (images), Android (POIs, images, directions) | POI data and photos | `.env` or local scheme `GOOGLE_PLACES_API_KEY` / gradle |
| Google Cloud TTS | iOS (Android via provider config) | High-quality voices | `GOOGLE_CLOUD_API_KEY` |
| Apple MapKit / AVSpeech | iOS | POI search, routing, on-device TTS | none |
| Android TTS, Open-Meteo, Wikipedia/Commons | Android / both | TTS, weather, free narrative content and images | none |
| Yelp, OpenWeatherMap, NewsAPI | optional | Images, weather and local news | `YELP_API_KEY`, `OPENWEATHERMAP_API_KEY`, `NEWS_API_KEY` |

iOS reads keys from the process environment. `EnvironmentLoader` loads `.env` when one is found, and an Xcode scheme environment variable also works when the app is launched from Xcode. When a key is missing, `ServiceConfiguration` reports the service as not configured and the app falls back to free sources. Android injects keys as `BuildConfig` fields from `AIRoadTripToursAndroid/gradle.properties` (copy `gradle.properties.example`).

**Security history:** before 2026-12-20 a Google API key was hardcoded in two Android files, the shared Xcode scheme and five docs, and older commits contain a second key. The repo is public, so both keys must be treated as compromised and rotated. Removing them from the current files does not remove them from git history.

## Platform status (summary)

- **iOS:** feature-complete prototype through roughly Phase 4 plus the later work: route-based tours, interactive audio tour with a map that zooms to each POI as it is introduced, offline packages, social and marketplace features (local only), cost tracking with an admin analytics view, CarPlay, and a video launch screen. Ran on simulators and on an iPad (January 2026 commits). No App Store build exists.
- **Android:** much of the UI was added in the June 2026 "save changes" commit (audio tour, marketplace, collaborative tours, photo capture, admin cost analytics, vehicle manager view model). The Range Calculator screen is still missing, the Android Auto screens are stubs and marketplace view models use placeholder data (`TODO: Replace with actual service call`). The parity docs disagree with each other and with the code (see below), so treat the code as the source of truth.
- **Backend:** `Server/` Central API is built and tested in CI. **Not deployed yet**: it needs a Container Apps environment, `Server/infra/setup-azure.sh` run once by the owner and the manual "Deploy Central API" workflow. Its `prototypes` database and `central_api` login are on the PostgreSQL server that all ProDataMan projects share, managed by `infra/shared-postgres.sh` in the vending repository. PHASE_5_BACKEND.md and 05_SERVER_ARCHITECTURE.md describe a much larger architecture that was deliberately not followed, to keep costs down.

## Context budget: which docs to read

There are about 70 Markdown files. Read only what the task needs.

**Current, read when relevant**
- `README.md`: overview, features and setup
- `AGENTS.md`, `STATE.md`, `skills/roadtrip-dev/SKILL.md`: rules, state and procedures
- `ProjectRequirements/01–06`: specs (aspirational in places, check against the code)
- Setup guides: `GETTING_API_KEYS.md`, `GOOGLE_API_SETUP.md`, `QUICK_START.md`, `IOS_APP_SETUP.md`, `CARPLAY_SETUP.md`, `AUDIO_TOUR_SETUP.md`, `VOICE_GUIDE.md`, `APP_ICON_SETUP.md`, `LAUNCH_SCREEN_SETUP.md`, `TESTING_GUIDE.md`, `OPEN_PROJECT_INSTRUCTIONS.md`, `RUN_IOS_APP_SIMPLE.md`, `AIRoadTripToursAndroid/README.md`, `AIRoadTripToursAndroid/BUILD_AND_RUN.md`, `AIRoadTripToursAndroid/ANDROID_STUDIO_SETUP.md`

**Feature design references (accurate when written, check the code for later changes)**
- `INTERACTIVE_AUDIO_TOUR.md`, `ROUTE_BASED_TOURS.md`, `POI_SELECTION.md`, `SOCIAL_FEATURES.md`, `OFFLINE_SUPPORT.md`, `NARRATION_CACHING_IMPLEMENTATION.md`, `LIVE_DATA_INTEGRATION.md`
- Cost: `AI_COST_TRACKING_IMPLEMENTATION.md`, `COMPREHENSIVE_COST_TRACKING_PROGRESS.md`, `COST_REDUCTION_PLAN.md`, `AIRoadTripToursAndroid/IOS_COST_TRACKING_IMPLEMENTATION.md`
- Android: `PROVIDER_ARCHITECTURE.md`, `AUDIO_TOUR_IMPLEMENTATION.md`, `DATA_LAYER_SUMMARY.md`, `API_UPDATES.md`, `WEATHER_API_CONFIG.md`
- Community details, XP and moderators: `docs/features/COMMUNITY_DETAILS.md` (design, Dec 2026)
- Plans: `FUTURE_FEATURES.md`, `PHASE_5_BACKEND.md`, `PRODUCTION_APP.md`

**Historical snapshots, skip unless you are investigating history** (each is marked with a banner)
- `PROJECT_STATUS.md` was replaced by STATE.md, and the old Dec 2025 content was removed.
- `TODO_SESSION_CONTINUATION.md` (Jan 2026 map-zoom session log), `MVP_SUMMARY.md`, `IOS_APP_READY.md`, `IOS_APP_RUNNING.md`, `CREATE_IOS_APP.md`, `DIRECTORY_STRUCTURE_FIX.md`, `PACKAGE_REFERENCE_FIX.md`
- Android: `SPRINT_1/2/3_COMPLETE.md`, `MVP_COMPLETE.md`, `BUILD_CONFIGURATION_COMPLETE.md`, `ROADMAP.md`, `ANDROID_FEATURE_PARITY.md` (says 26%, which is outdated), `ANDROID_HIGH_PRIORITY_FEATURES_IMPLEMENTATION.md`, and `PLATFORM_FEATURE_PARITY_ANALYSIS.md` at the root (closer to current but unverified)

## Known discrepancies and debt

- **Unverified parity:** the three parity documents contradict each other. Rebuild one parity table from the code before planning Android work.
- **Server CI:** `.github/workflows/server-ci.yml` runs on Linux (swift:6.2): the 10 server tests plus a Docker image build and `/health` smoke test. Deployment is `.github/workflows/server-deploy.yml`, run manually.
- **iOS CI:** `.github/workflows/ios-ci.yml` runs on GitHub's macOS 26 runner. It runs the package tests on an iPhone simulator and builds the app. Check results with `gh api repos/ProDataMan/AIRoadTripTours/commits/<sha>/check-runs`; errors are surfaced as annotations. There is no Android CI yet.
- **Stories are cached on each device:** `FileStandardNarrationStore` saves them locally. A story is shared across users only once a backend stores the same records. Wikipedia-sourced stories are CC BY-SA, so attribution must be shown (the Drive list does this).
- **Two incompatible fact designs:** `UserContributedFact` is keyed by a POI UUID that changes on every search. The new community-details design ([docs/features/COMMUNITY_DETAILS.md](features/COMMUNITY_DETAILS.md)) keys facts by `POIKey`.
- `Scripts/copy-env-file.sh` is not an Xcode build phase, so `.env` is not bundled into device builds. Set keys in a local (unshared) scheme, or wire up the script.
- Several large binaries are committed (`AIRoadTripTours.mp4` plus three copies of `LaunchVideo.mp4` at about 1.2 MB each, and PNG icons). Consider Git LFS or deduplicating them.
- iOS `CollaborativeTourView` has nine TODO actions (add POI, permissions, invitations) that need a backend.
- `.gitignore` lists `AIRoadTripToursAndroid/gradle.properties` twice. This is harmless.
