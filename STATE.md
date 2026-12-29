# AI Road Trip Tours · current state

Replaced at every checkpoint, on master only. History is in [devlog/](devlog/). Workflow and claims rules: [AGENTS.md](AGENTS.md).

**Updated:** 2026-12-29 (UTC) by Claude (Opus 5.6, laptop session)

## Where things stand

- **master** contains PRs #1 to #4 (docs, Drive A→B, `Server/`, this handoff layout), #6 (sight photos: upload, moderator approval, private storage) and #7 (photo gallery, Your photos, photo moderation in the app and web console). The server is not deployed.
- **PR #8** `feature/moderator-applications` (draft): travelers apply to moderate in the iOS app; the owner decides and audits probation in the web console. Its design, plan and devlog are on that branch.
- **PR #5** `feature/android-usage-tracking` (draft, CI green): Android API usage tracking, narration planner, AI completion cache, vehicle manager and offline downloads, plus the first Android CI.

## Verified vs not

- PRs #6 and #7: all CI checks passed on their last commits before merging. Check the CI run on master for the merged result.
- PR #8, on the laptop: 30 server tests, and the console flow in Chrome against a local server. The iOS build and tests run in CI; see the PR.
- PR #5 at 3ac2700, in CI: debug app build, 45 `domain` tests and 26 `data` tests. `core` has no tests, so it is only compiled.
- Not verified: the Android app, or any photo or moderator screen on a device or simulator; real Azure Blob storage; the server against Azure Postgres; the iOS app against a live server; real MapKit/Wikipedia results, audio and GPS on a device.

## Next action

Owner: review PR #8 (try Drive → Server → Become a moderator in the simulator, then decide in the console) and merge it when CI is green. Try PR #5 on an Android device or emulator, starting with My Vehicles, Offline Downloads and Admin cost analytics.
**Success:** both PRs are on master with CI green.

Then, for the next session: the "that's wrong" button during narration (`NowPlaying` in `Sources/AIRoadTripToursApp/DriveTourSession.swift` needs a detail id; the `report` endpoint exists).

## Blockers (owner)

1. Rotate the two exposed Google API keys. They are gone from the current files but remain in public git history.
2. Run `bash Server/infra/setup-azure.sh` on a Mac. It now also asks whether to create photo storage (roughly $0.02 per GB a month). Then run Actions → **Deploy Central API**, make the `central-api` GHCR package public, and connect the app (Drive → Server).
3. Road-test Drive A→B on a device.

## Claims

| Task | Branch | Who | Claimed (UTC) | Expires (UTC) |
|---|---|---|---|---|
| "That's wrong" button during narration | feature/flag-narration | Claude Code (Opus 5.6, laptop) | 2026-12-29 09:12 | 2026-12-29 13:12 |
| Use the shared PostgreSQL server | infra/shared-postgres | Claude Code (Opus 5.6) | 2026-12-29 08:35 | 2026-12-29 12:35 |
