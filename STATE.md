# AI Road Trip Tours · current state

Replaced at every checkpoint, on master only. History is in [devlog/](devlog/). Workflow and claims rules: [AGENTS.md](AGENTS.md).

**Updated:** 2026-12-29 (UTC) by Claude (Opus 5.6, laptop session)

## Where things stand

- **master** contains PRs #1 (docs, hardcoded key removed), #2 (Drive A→B tab: sights visible from the road, saved stories, live intro and outro), #3 (`Server/`, the Vapor Central API, connected to the iOS Drive tab; not deployed) and #4 (this handoff layout).
- **PR #5** `feature/android-usage-tracking` (draft, CI green): Android API usage tracking, narration planner, AI completion cache, vehicle manager and offline downloads, plus the first Android CI. `domain` tests are back on.
- **PR #6** `feature/sight-photos` (draft, CI green): photo upload for sights, moderator approval and private storage on the server; an upload sheet in the iOS Drive tab.
- **PR #7** `feature/photo-gallery` (draft, CI green, based on #6): photo gallery for each sight, Your photos, and photo moderation in the iOS app and the web console. Its devlog entry is on that branch.
- History: [devlog/2026-12-29-android-ci-and-sight-photos.md](devlog/2026-12-29-android-ci-and-sight-photos.md).

## Verified vs not

- PR #5 at 3ac2700, in CI: debug app build, 45 `domain` tests and 26 `data` tests. The `core` module has no tests, so its check only proves that it compiles.
- PR #6 at 5ebdf4f, in CI: 18 server tests, Docker build with `/health` check, 131 Core and 7 Services iOS tests, iOS app build. Locally: a real upload, approval and download with metadata removed.
- PR #7 at 4dad4a5, in CI: 19 server tests, Docker build, the same iOS tests and the app build. Locally: the web console's photo queue in Chrome against a real server. A later commit on the branch changes only a console text color and the devlog.
- Not verified: the Android app or any of the photo screens on a device, simulator or emulator, real Azure Blob storage, real MapKit/Wikipedia results, audio and GPS on a device, the server against Azure Postgres, the iOS app against a live server.

## Next action

Owner: try PR #5 on an Android device or emulator, starting with My Vehicles, Offline Downloads and Admin cost analytics, then mark it ready and merge. Review and merge PR #6, then change the base of PR #7 to master and merge it.
**Success:** all three PRs are on master with CI green.

Then, for the next session: the moderator application flow (start at `Server/Sources/CentralCore/CommunityRules.swift` and [COMMUNITY_DETAILS.md](docs/features/COMMUNITY_DETAILS.md)), and the "that's wrong" button during narration.

## Blockers (owner)

1. Rotate the two exposed Google API keys. They are gone from the current files but remain in public git history.
2. Run `bash Server/infra/setup-azure.sh` on a Mac. It now also asks whether to create photo storage (roughly $0.02 per GB a month). Then run Actions → **Deploy Central API**, make the `central-api` GHCR package public, and connect the app (Drive → Server).
3. Road-test Drive A→B on a device.

## Claims

| Task | Branch | Who | Claimed (UTC) | Expires (UTC) |
|---|---|---|---|---|
| Moderator application flow | feature/moderator-applications | Claude Code (Opus 5.6, laptop) | 2026-12-29 08:55 | 2026-12-29 12:55 |
| Use the shared PostgreSQL server | infra/shared-postgres | Claude Code (Opus 5.6) | 2026-12-29 08:35 | 2026-12-29 12:35 |
