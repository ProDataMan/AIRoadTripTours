# Current state and project history

This is the shared, model-neutral record of where the work stands. Every contributor (Claude, ChatGPT, Grok or a person) updates it at the end of each cycle, as described in [AGENTS.md](../../AGENTS.md).

## Resume here · 2026-12-20

Branch `docs/handoff-context-management`, based on master `1bf1c88`, adds the handoff system, rewrites the README and removes a hardcoded Google API key from the current files. Merge it into `master` before starting new work, unless the owner says otherwise.

**Blocking for the owner:** rotate the two Google API keys that were exposed in this public repo (prefixes `AIzaSyAC…` and `AIzaSyC9…`). They remain in git history.

**Next task:** on a Mac, establish a baseline. Run `swift test --no-parallel` and build the iOS app in a simulator. Then, in `AIRoadTripToursAndroid`, run `./gradlew assembleDebug test` with a local `gradle.properties`. Record the results under *Evidence*. That confirms the Android key change (`POIRepository.kt` and `NavigationServiceImpl.kt` now read `BuildConfig.GOOGLE_PLACES_API_KEY`) compiles. After that, rebuild a single iOS/Android parity table from the code (see CONTEXT.md, *Known discrepancies*) and choose the next feature with the owner.

## Decisions

- 2025-12: Swift package with Core, Services, App and Demo modules plus a thin Xcode shell. Swift Testing, strict concurrency and protocol-oriented design.
- 2025-12 to 2026-01: the iOS app is the reference implementation. Android follows a Clean Architecture design with `app/core/data/domain` modules.
- 2026-01-05: narration and images use free sources first (Wikipedia/Commons, Yelp) and Google Places only as a fallback, to cut costs (`8ad327d`, `0ab962f`, `0ab733f`). xAI Grok `grok-4` is the narration model on iOS.
- 2026-01-05: the map zooms to each POI as narration introduces it, implemented with a NotificationCenter workaround because `@Observable` changes did not reach views across a sheet boundary (`d1d556d`). Details are in TODO_SESSION_CONTINUATION.md.
- 2026-12-20: handoff conventions copied from the owner's AI-Director repo (AGENTS.md entry point, model pointer files, one shared HANDOFF.md). Historical root docs were kept in place with banners rather than moved, to preserve links.

## Evidence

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
