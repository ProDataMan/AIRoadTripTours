# AI Road Trip Tours

AI-powered guided audio tours for road trippers and Sunday drivers. The app learns what you are interested in, finds points of interest along your route and narrates each one as you approach it. It also keeps EV drivers within a safe range.

> **Status: pre-release prototype (December 2026).** The iOS app is the reference implementation and runs in simulators and on devices from Xcode. The Android app has most screens in place but is not yet at full parity. There is no backend, so community and marketplace data is stored on the device. Nothing has been published to the App Store or Play Store.
>
> **Contributors and AI assistants:** start with [AGENTS.md](AGENTS.md). Current state and the next task are in [docs/handoff/HANDOFF.md](docs/handoff/HANDOFF.md).

## Features

| Area | What it does | iOS | Android |
|---|---|:-:|:-:|
| **Drive A→B** (new) | Enter a start and destination to see every sight visible from the road, in order, with its mile marker and side. Narration has three parts: a live intro ("Antoine, look to your left… in about 30 seconds"), a saved reusable story, then a live outro that sets up the next sight. Simulated or GPS drive. | ✅ | ❌ |
| Onboarding & profile | Interests, preferences, vehicles, 90-day trial and premium flags | ✅ | ✅ (no separate edit-profile or preferences screens) |
| POI discovery | Search, interest filtering, MapKit / Google Places, Wikipedia and Commons enrichment, Yelp images | ✅ | ✅ |
| Tour planning | Interest-based selection, route-based tours, route optimisation, tour introduction | ✅ | ✅ |
| AI narration | xAI Grok narration, summary and detail levels, user-contributed facts mixed in, narration caching | ✅ | ✅ (Grok or OpenAI) |
| Audio tour | Proximity- and geofence-triggered narration, Google Cloud TTS or on-device voices, full-screen map that zooms to the POI being introduced, pause and resume | ✅ | ✅ |
| Navigation | Real-time location, turn-by-turn handoff, traffic-aware ETA, route-adherence detection | ✅ | ✅ |
| EV range | Range estimate with cold weather, cold soak, elevation and safety buffer; trip safety check; vehicle manager | ✅ | ⚠️ vehicle manager only, no range calculator |
| Live data | Weather (OpenWeatherMap / Open-Meteo) and local news | ✅ | ✅ |
| Offline | Downloadable tour packages, audio and image caches, connectivity monitoring | ✅ | ✅ |
| Community | Shared tours, collaborative tours, fact contribution and voting, photos, ratings | ✅ local only | ✅ local or placeholder data |
| Community details & XP (new) | Add details or story corrections to a sight; others review them; moderators verify; approved details are spoken after the story, with credit; XP for every step | ✅ with the Central API | ❌ |
| Marketplace | Browse and buy creator tours, creator dashboard | ✅ local only | ⚠️ placeholder data |
| Cost tracking | Per-call AI and API cost tracking, admin analytics, CSV export | ✅ | ✅ |
| In-car | CarPlay / Android Auto | ✅ CarPlay | ⚠️ stubs |
| History & stats | Tour history, statistics | ✅ | ✅ history |

✅ implemented · ⚠️ partial. Implemented means the code exists. See HANDOFF.md for what has actually been verified recently.

## Repository layout

```
Package.swift                     Swift package (tools 6.2, iOS 17 / macOS 14)
Sources/
  AIRoadTripToursCore/            Domain models and logic (users, EVs, range, POIs, tours, narration, cost)
  AIRoadTripToursServices/        Location, narration (xAI), TTS, POI sources, caching, offline, community
  AIRoadTripToursApp/             SwiftUI app: 7 tabs, onboarding, CarPlay, admin analytics
  AIRoadTripToursDemo/            CLI demo
Tests/                            Swift Testing suites (~114 tests)
AIRoadTripToursIOSApp*            Xcode app shell linking AIRoadTripToursApp (project.yml for XcodeGen)
AIRoadTripToursAndroid/           Kotlin + Jetpack Compose app (app / core / data / domain modules)
ProjectRequirements/              Product, feature, API, architecture, server and Android specs
Server/                           Central API: small Vapor service (shared stories, community details, XP)
docs/handoff/                     Cross-model handoff: HANDOFF, CONTEXT, SKILLS
Scripts/                          handoff-status.sh (context snapshot and secret scan), copy-env-file.sh
```

## Getting started

### API keys (never commit them, this repo is public)

```sh
cp .env.example .env                                                                  # iOS / Swift
cp AIRoadTripToursAndroid/gradle.properties.example AIRoadTripToursAndroid/gradle.properties   # Android
```

Fill in `XAI_API_KEY`, `GOOGLE_PLACES_API_KEY` and `GOOGLE_CLOUD_API_KEY` (plus `OPENAI_API_KEY` for Android if you want it). Every key is optional: the app falls back to free sources and on-device voices. See [GETTING_API_KEYS.md](GETTING_API_KEYS.md). To run Xcode builds with keys, set them as environment variables in a **non-shared** scheme.

### iOS (macOS with Xcode 26.x)

On every push, CI (`.github/workflows/ios-ci.yml`, macOS 26 runner) runs the package tests on an iPhone simulator and builds the app.

```sh
swift test --no-parallel                  # package tests
open AIRoadTripToursIOSApp.xcodeproj      # pick an iPhone simulator, ⌘R
```

### Android (JDK 17, Android SDK 34)

```sh
cd AIRoadTripToursAndroid
./gradlew assembleDebug test
```

More detail: [QUICK_START.md](QUICK_START.md), [IOS_APP_SETUP.md](IOS_APP_SETUP.md), [CARPLAY_SETUP.md](CARPLAY_SETUP.md), [AIRoadTripToursAndroid/README.md](AIRoadTripToursAndroid/README.md) and [docs/handoff/SKILLS.md](docs/handoff/SKILLS.md).

## Working across AI models

This repo is set up so that Claude, ChatGPT/Codex, Grok or a person can pick up the work from the repository alone:

- **[AGENTS.md](AGENTS.md):** universal entry point and the checkpoint rule (update the handoff before stopping or running out of context). `CLAUDE.md` and `GROK.md` point to it.
- **[HANDOFF.md](docs/handoff/HANDOFF.md):** *Resume here*, decisions, evidence and a dated log with a checkpoint template.
- **[CONTEXT.md](docs/handoff/CONTEXT.md):** architecture, services and a *context budget* that marks which of the ~70 docs are current and which are historical.
- **[SKILLS.md](docs/handoff/SKILLS.md):** portable build, test, porting and handoff procedures.
- **`bash Scripts/handoff-status.sh`:** one-command orientation (branch, commits, dirty files, *Resume here*) plus a secret scan. Use `--scan` as a pre-commit hook.

## Roadmap

1. Road-test Drive A→B on a device. Re-establish an Android baseline (see HANDOFF.md).
2. Close the Android gaps: range calculator, real marketplace data, Android Auto.
3. **Backend, started:** [Server/](Server/README.md) is a small Vapor service on the existing Azure Postgres server and Container Apps environment, adding about $0/month. It holds accounts and XP, a **shared story cache** (each place written once for every user, by AI on the server, so the xAI key can leave the app) and community details with reviews and moderator verification ([design](docs/features/COMMUNITY_DETAILS.md)). Next: deploy it, then add photos and the moderator applications. See [PHASE_5_BACKEND.md](PHASE_5_BACKEND.md) and [ProjectRequirements/05_SERVER_ARCHITECTURE.md](ProjectRequirements/05_SERVER_ARCHITECTURE.md).
4. Beta (TestFlight / Play internal testing), then store release. More ideas: [FUTURE_FEATURES.md](FUTURE_FEATURES.md).

## License

Proprietary. All rights reserved.
