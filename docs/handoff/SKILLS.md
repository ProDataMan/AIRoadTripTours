# Portable development skills

Procedures that any coding assistant or person can run from this repository. They need no vendor-specific memory, plugins or accounts. When you discover a repeatable procedure, add it here.

## 1. Take over a session (any model)

```sh
bash Scripts/handoff-status.sh        # branch, commits, dirty files, Resume here, secret scan
git log --stat -3                     # what the last contributor touched
```

Then read *Resume here* in HANDOFF.md and [CONTEXT.md](CONTEXT.md). Use the context-budget list in CONTEXT.md to avoid loading historical docs. Confirm that the stated next task still matches the code before you start.

## 2. Hand off, or checkpoint before your context runs low

1. Stop editing once a unit of work compiles or is clearly marked partial.
2. Rewrite *Resume here* with today's date, the branch, the state and **one** concrete next action with its starting file.
3. Append a log entry using the template in HANDOFF.md. Record checks you actually ran and checks still pending.
4. Run `bash Scripts/handoff-status.sh --scan`, then commit the handoff together with the code and push (when authorised).
5. Give the next contributor the branch name and the restart prompt from AGENTS.md.

If you are close to the limit, a short but accurate entry is better than none. Note "partial" and list unfinished edits.

## 3. Configure API keys safely

- **Swift/iOS:** `cp .env.example .env` and fill it in (it is gitignored). When running from Xcode, you can instead add keys under Edit Scheme → Run → Environment Variables in a **non-shared** scheme. The shared scheme carries a disabled placeholder `SET_LOCALLY_DO_NOT_COMMIT`. Never enable it with a real value and commit it.
- **Android:** `cp AIRoadTripToursAndroid/gradle.properties.example AIRoadTripToursAndroid/gradle.properties` and fill it in (gitignored). Code reads keys from `BuildConfig.*`. Never put a key in a Kotlin constant.
- Before committing, run `bash Scripts/handoff-status.sh --scan`. To install it as a pre-commit hook, see the header of the script.
- If a key ever reaches GitHub, rotate it in the provider console first, then clean the files. History cleanup (`git filter-repo`) needs the owner's approval.

## 4. Build and test the Swift package (macOS, Xcode 26.x)

```sh
swift build
swift test --no-parallel          # about 114 Swift Testing cases, mostly in AIRoadTripToursCoreTests
swift run AIRoadTripToursDemo     # CLI smoke test of core logic
```

Linux containers usually lack the Apple SDK frameworks (MapKit, AVFoundation, SwiftUI), so only `AIRoadTripToursCore` may build there. Record which platform you tested on.

## 5. Run the iOS app

```sh
open AIRoadTripToursIOSApp.xcodeproj    # or regenerate it first: xcodegen generate (uses project.yml)
```

Pick an iPhone simulator and press ⌘R. Use a simulated location along a route (Xcode → Debug → Simulate Location or a GPX file) to exercise proximity narration. For CarPlay, see CARPLAY_SETUP.md. `NavigationSimulator.swift` can drive a route without moving.

## 6. Build and test Android

```sh
cd AIRoadTripToursAndroid
./gradlew assembleDebug
./gradlew test                   # unit tests in data/ and domain/
./gradlew installDebug           # device or emulator attached
```

This needs JDK 17 and Android SDK 34. A cloud workspace without the SDK cannot verify Android changes, so say so in the handoff.

## 7. Port a feature from iOS to Android

1. Find the iOS source of truth in `Sources/AIRoadTripToursApp` (view and manager) and `Sources/AIRoadTripToursServices`.
2. Put models in `core/models`, interfaces and use cases in `domain`, implementations in `data` and UI in `app/ui/screens` plus a view model.
3. Wire it into `app/navigation/AppNavigation.kt` and Hilt modules.
4. Add a unit test in `domain` or `data`, then update the parity table in CONTEXT.md.

## 8. Add or change an external API

1. Add the key to `.env.example` and `gradle.properties.example` with a placeholder value only.
2. iOS: read it through `ServiceConfiguration` with an `is…Configured` check and a free fallback.
3. Android: add a `buildConfigField` in `data/build.gradle.kts` and inject it.
4. Record pricing in `AIModelPricing` / `APIServicePricing` (both platforms) so cost analytics stay correct.
5. Update the services table in CONTEXT.md and GETTING_API_KEYS.md.

## 9. Keep docs truthful

When you finish a feature, update README.md (features and status), CONTEXT.md (architecture, services and doc status) and HANDOFF.md (log). Do not add a new root-level `*_COMPLETE.md` or session-log file. That history belongs in the HANDOFF.md log.

## 10. Test Drive A→B

1. Run the app (simulator or device) and open the **Drive** tab.
2. Enter a start (or leave it blank to use the current location) and a destination, for example *Palace of Fine Arts, San Francisco* → *Sausalito*. Tap **Find what I'll see**.
3. Check the list: sights appear in route order, with mile marker, left/right and distance off the road. Each row shows "Writing story…" until the story is saved.
4. Tap a sight to preview its intro, story, community and outro narration.
5. Choose a speed, tap **Simulate the drive**, then use **Skip ahead to the next sight** to hear each one without waiting through the whole drive.
6. Real drive: **Start real drive (GPS)** with the phone mounted. A passenger should handle the phone.

Tuning knobs: `RoadsideVisibility.default` (how far each kind of place can be seen), `DriveByTourPlanner.plan(minimumSpacingMeters:maximumStops:)`, `DriveByScheduler.leadTimeSeconds` (when the intro starts) and `StandardNarrationProvider.targetWords`. Saved stories live in Application Support at `DriveBy/standard-narrations.json`. Delete that file to force them to be rewritten.

## 11. Read CI results without the Actions UI

```sh
SHA=$(git rev-parse HEAD)
gh api repos/ProDataMan/AIRoadTripTours/commits/$SHA/check-runs --jq '.check_runs[] | [.id,.status,.conclusion] | @tsv'
gh api repos/ProDataMan/AIRoadTripTours/check-runs/<id>/annotations --jq '.[].message'   # compiler errors and test totals
```

## 12. Work on the Central API (Server/)

- Local: `cd Server && swift run CentralAPI serve` (uses SQLite, console at http://127.0.0.1:8080). Run `swift test` for the tests.
- Add a route: put it in a controller under `Sources/CentralAPI/Apps/<App>/`, register it in `configure.swift` → `routes`, add or extend a migration (never edit a migration that has already shipped: add a new one), and add an XCTVapor test in `Tests/CentralAPITests`.
- Rules and thresholds live in `Sources/CentralCore/CommunityRules.swift` and are unit-tested there.
- Keep `PlaceName.normalize` in sync with the iOS `POIKey.normalize`.
- Deploy: run `Server/infra/setup-azure.sh` once, then Actions → "Deploy Central API". Logs: `az containerapp logs show -g vending-platform-rg -n central-api --follow`.
- Cost guardrails: scale-to-zero, max 1 replica, `AI_DAILY_LIMIT`. Check usage with `GET /v1/admin/stats`. Do not raise `--min-replicas` without asking the owner.
