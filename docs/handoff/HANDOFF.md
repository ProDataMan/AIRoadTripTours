# Current state and project history

This is the shared, model-neutral record of where the work stands. Every contributor (Claude, ChatGPT, Grok or a person) updates it at the end of each cycle, as described in [AGENTS.md](../../AGENTS.md).

## Resume here · 2026-12-20 (night)

Branches stack: `docs/handoff-context-management` (PR #1) → `feature/drive-by-tour` (PR #2) → **`feature/central-api`** (active). That branch adds `Server/`, a small Vapor Central API (accounts, XP, shared story cache, community details with reviews and moderator verification) and connects the iOS Drive tab to it. CI is green: 10 server tests, and 131 + 5 iOS tests with the app build.

**Blocking for the owner, in order:**
1. Rotate the two exposed Google API keys.
2. Run `bash Server/infra/setup-azure.sh` on a Mac (az, gh and psql installed). It creates the `prototypes` database and `central_api` login on the vending Postgres server and sets the deploy secrets. Copy `AZURE_CREDENTIALS` from the vending repo's service principal if it's missing.
3. Run Actions → **Deploy Central API**, make the `central-api` GHCR package public, and connect the app (Drive → Server).

**Next development task:** a photo upload for sights (Azure Blob storage, cheap, with license and location metadata per COMMUNITY_DETAILS.md). Then the moderator application flow in the console, and the "that's wrong" button during narration (the `report` endpoint exists; it needs a detail id in `NowPlaying`).

## Decisions

- 2025-12: Swift package with Core, Services, App and Demo modules plus a thin Xcode shell. Swift Testing, strict concurrency and protocol-oriented design.
- 2025-12 to 2026-01: the iOS app is the reference implementation. Android follows a Clean Architecture design with `app/core/data/domain` modules.
- 2026-01-05: narration and images use free sources first (Wikipedia/Commons, Yelp) and Google Places only as a fallback, to cut costs (`8ad327d`, `0ab962f`, `0ab733f`). xAI Grok `grok-4` is the narration model on iOS.
- 2026-01-05: the map zooms to each POI as narration introduces it, implemented with a NotificationCenter workaround because `@Observable` changes did not reach views across a sheet boundary (`d1d556d`). Details are in TODO_SESSION_CONTINUATION.md.
- 2026-12-20: The backend is a **small** Vapor service, not the PHASE_5 architecture, because the owner wants it under $20/month and he is the only user for now. It reuses the vending platform's Azure Postgres flexible server (separate database and login, no new cost) and Container Apps environment (scale to zero, 0.25 vCPU, max 1 replica). The image lives on GHCR. SQLite is used locally and in tests. Bearer tokens are stored hashed, registration needs a key, and xAI calls happen on the server under a daily cap.
- 2026-12-20: Drive A→B narration is split into an intro (template, composed live), a story (written once per place, saved, direction-neutral), approved community details (separate slot, max 2) and an outro (template, composed live). Templates rather than AI calls for the intro and outro, so they are free, instant and the timing stays accurate. Places are identified by `POIKey` (normalized name plus a 750 m match), because the UUIDs from MapKit and Wikipedia change on every search.
- 2026-12-20: "Visible from the road" is a distance-by-category heuristic with tag overrides (a bridge counts within 3 km, a mountain within 15 km, a café within 80 m). It has no terrain or line-of-sight data.
- 2026-12-20: handoff conventions copied from the owner's AI-Director repo (AGENTS.md entry point, model pointer files, one shared HANDOFF.md). Historical root docs were kept in place with banners rather than moved, to preserve links.

## Evidence

- 2026-12-20, `feature/central-api` at `7cc7a54`: Server CI (Linux, swift:6.2) ran 10 XCTest cases: the rules, and API flows on in-memory SQLite (submit → 5 reviews → moderator verify → narrated → XP 32/3/5). iOS CI passed with 131 Core and 5 Services tests, and the app builds with the API client. **Not yet run:** the server against real Azure Postgres, a deployment, the iOS app talking to a live server, or the Docker image smoke test (added in this commit; check its result).

- 2026-12-20, `feature/drive-by-tour` at `ba83a17`: GitHub Actions on macOS 26 reported `** TEST SUCCEEDED **` with 131 Core tests in 30 suites and 5 Services tests in 3 suites, and the iOS app built for the simulator. **Not yet tested:** real MapKit and Wikipedia results, audio playback, GPS driving or behaviour on a device. Those need the owner's road test.

- 2026-12-20 (Linux cloud workspace, no Swift toolchain and no Android SDK): **no build or test ran.** Test counts and the feature inventory come from reading the source. The ~114 Swift tests were last reported passing in project docs (December 2025 to January 2026). That report has not been re-verified.
- `bash Scripts/handoff-status.sh` ran successfully on this branch. Its secret scan reported clean after the key removal.

## Checkpoint template

Copy this for each log entry, newest first.

```
### YYYY-MM-DD · <short title> · complete | partial | blocked
- Model/contributor, branch, base revision
- Goal and relevant owner decisions
- Changes: paths and why
- Checks run (where: Mac / simulator / device / Android emulator / none) and results; checks still pending
- Uncommitted work, blockers, recovery steps
- Next action, starting file, how to tell it worked
```

## Development log

### 2026-12-20 · Central API and app integration · complete (not deployed)

- Claude (Opus 5.5), branch `feature/central-api`. The owner asked for a central API service shared by his prototypes on the existing Azure Postgres, under $20/month, kept small (Vapor, with simple HTML if needed), and to continue the community-details work.
- Read the vending repo's deploy workflow (read only, no changes). It uses resource group `vending-platform-rg`, Postgres flexible server `swift-vending-db-production` (Burstable B1ms, PG 15) and Container Apps environment `swift-vending-env-production`.
- Added `Server/` (CentralCore rules; CentralAPI with accounts, admin, stories and community controllers; console `Public/index.html`; Dockerfile; `infra/setup-azure.sh`), plus the workflows `server-ci.yml` and `server-deploy.yml`. In iOS: `CentralAPIClient` (Keychain token, settings), server-first `StandardNarrationProvider`, community details in narration, a Server settings sheet, and a community detail / correction composer.
- Open: deployment by the owner, photo uploads, moderator applications, the in-car "that's wrong" button, and cost tracking for server AI calls in the admin view (`ai_calls` table exists).

### 2026-12-20 · Drive A→B and community-details design · complete (device test pending)

- Claude (Opus 5.5), branch `feature/drive-by-tour`, base `cbf64c5`. The owner wanted to test A→B "what will I see from the road" today, with each place's narration saved once and a dynamic intro and outro. He also asked for a design for community details, XP and moderators.
- Core `DriveBy/*` (geometry, visibility, planner, story store, composer, scheduler). Services `RouteCorridorPOIService` and `StandardNarrationProvider`. App `DriveTourView` and `DriveTourSession`, plus a Drive tab with tag 7. Tests `DriveByTests.swift` and `DriveByServicesTests.swift`. CI `.github/workflows/ios-ci.yml`. Design doc `docs/features/COMMUNITY_DETAILS.md`. README, CONTEXT and SKILLS updated.
- Checks: CI passed, as recorded under Evidence. The classifier was also checked against 19 sample Wikipedia descriptions in Python.
- Open: the community slot is not fed any data (it needs the backend and a `POIKey`-keyed fact store). Grok calls for stories are not yet recorded in cost tracking. The live drive is untested on a device.

### 2026-12-20 · Handoff system, doc refresh, key removal · complete (unverified builds)

- Claude (Opus 5.5) on branch `docs/handoff-context-management`, base `1bf1c88`. The owner asked for a full analysis, a status update, the cross-model handoff and context-management setup, and docs brought up to date.
- Added `AGENTS.md`, `CLAUDE.md`, `GROK.md`, `docs/handoff/{HANDOFF,CONTEXT,SKILLS}.md` and `Scripts/handoff-status.sh` (context snapshot, redacted secret scan and an optional pre-commit hook).
- Rewrote `README.md` to match the current feature set, which had stalled at Phase 1. Replaced `PROJECT_STATUS.md` with a pointer to this file. Added "historical snapshot" banners to stale docs. Fixed the Android README (minSdk 29 instead of 26, and the API-keys doc link).
- Security: replaced the hardcoded Google key in `AIRoadTripToursAndroid/data/.../POIRepository.kt` and `.../NavigationServiceImpl.kt` with `BuildConfig.GOOGLE_PLACES_API_KEY`. Disabled the key in the shared Xcode scheme and replaced its value with a placeholder. Redacted the key from five docs.
- Checks: ran the script, `bash -n` and a repo-wide grep for `AIza…`. **No Swift or Gradle build ran**, because no toolchain was available.
- Next: see *Resume here*.

### 2026-06-08 · Android feature push · (reconstructed from git)

- `2aa41cf` "save changes" added most Android screens and view models (audio tour, marketplace, collaborative tours, photo capture, admin cost analytics, navigation destination, vehicle manager), Room DAOs and cost models. `4d68b91`/`1bf1c88` ignored `gradle.properties`, but the hardcoded keys stayed in source.

### 2026-01-03 → 01-08 · iOS polish and Android start · (reconstructed from git)

- Social features, CarPlay fixes, device signing, video launch screen and app icon, POI zoom during narration, a full-screen map with pause and resume, cost reduction through free data sources, requirements docs (`ProjectRequirements/`), the Android skeleton, then real-time location, geofencing, traffic-aware ETA and route-adherence detection (`10ce394`).
