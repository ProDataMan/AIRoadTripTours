# AI Road Trip Tours · current state

Replaced at every checkpoint, on master only. History is in [devlog/](devlog/). Workflow and claims rules: [AGENTS.md](AGENTS.md).

**Updated:** 2026-12-28 by Claude (Opus 5.6, laptop session)

## Where things stand

- **master** contains PRs #1 (docs, hardcoded key removed), #2 (Drive A→B tab: sights visible from the road, saved stories, live intro and outro), #3 (`Server/`, the Vapor Central API, connected to the iOS Drive tab; not deployed) and #4 (this handoff layout).
- **PR #5** `feature/android-usage-tracking` (draft): Android API usage tracking, narration planner, AI completion cache, vehicle manager and offline downloads. Android CI is being added on that branch. The `domain` module's unit tests are switched off in its `build.gradle.kts` and need turning back on.

## Verified vs not

- Verified in CI on 902dfbf (PR #3): 10 server tests, Docker build with `/health` check, 131 Core and 5 Services iOS tests, iOS app build.
- Not verified: any Android build or test, real MapKit/Wikipedia results, audio and GPS on a device, the server against Azure Postgres, the iOS app against a live server.

## Next action

Get PR #5 green in the new Android CI (start at `.github/workflows/android-ci.yml` and `AIRoadTripToursAndroid/domain/build.gradle.kts`), then merge it.
**Success:** the debug build and the unit tests of every module pass in CI.

Then: photo upload for sights (start at `Server/Sources/CentralAPI/Apps/` and [COMMUNITY_DETAILS.md](docs/features/COMMUNITY_DETAILS.md)), the moderator application flow, and the "that's wrong" button during narration.

## Blockers (owner)

1. Rotate the two exposed Google API keys. They are gone from the current files but remain in public git history.
2. Run `bash Server/infra/setup-azure.sh` on a Mac, then Actions → **Deploy Central API**, make the `central-api` GHCR package public, and connect the app (Drive → Server).
3. Road-test Drive A→B on a device.

## Claims

| Task | Branch | Who | Claimed (UTC) | Expires (UTC) |
|---|---|---|---|---|
| | | | | |
