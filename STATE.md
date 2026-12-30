# AI Road Trip Tours · current state

Replaced at every checkpoint, on master only. History is in [devlog/](devlog/). Workflow and claims rules: [AGENTS.md](AGENTS.md).

**Updated:** 2026-12-29 (UTC) by Claude (Opus 5.6, laptop session)

## Where things stand

- **master** contains PRs #1 to #4 (docs, Drive A→B, `Server/`, this handoff layout), #6 (sight photos: upload, moderator approval, private storage), #7 (photo gallery, Your photos, photo moderation in the app and web console) and #8 (moderator applications in the iOS app; decisions and probation audits in the web console). The server is not deployed.
- **PR #10** `feature/flag-narration` (draft): one-tap "That's wrong" during narration in the iOS Drive tab. No server changes.
- **PR #9** `infra/shared-postgres` (another session): moves the server to the shared PostgreSQL server. It touches `server-deploy.yml` and `Server/README.md`, which #8 also changed, so expect a small conflict.
- **PR #5** `feature/android-usage-tracking` (draft): Android API usage tracking, narration planner, AI completion cache, vehicle manager and offline downloads, plus the first Android CI, including 9 screen tests on an emulator.

## Verified vs not

- PRs #6, #7 and #8: all CI checks passed on their last commits before merging. Central API and iOS CI also passed on master at bc70d31.
- #8 also: the console flow in Chrome against a local server.
- PR #10: 138 Core tests on the laptop. The iOS build and tests run in CI; see the PR.
- PR #5 at f617e78, in CI: debug app build, 45 `domain` tests, 26 `data` tests and 9 screen tests on an Android 14 emulator (placeholder keys, network off). `core` has no tests, so it is only compiled. The iOS check had to be rerun because GitHub had no free Mac; confirm it on the PR. #5 has no iOS changes beyond master's.
- Not verified: the Android app on a phone, or with real search results, maps, narration or audio; any photo or moderator screen on a device or simulator; real Azure Blob storage; the server against Azure Postgres; the iOS app against a live server; real MapKit/Wikipedia results, audio and GPS on a device.

## Next action

Owner: review PR #10 (in the simulator, preview a sight and tap "That's wrong" during the story and during a community detail) and merge it when CI is green. Try PR #5 on an Android phone with real keys, starting with a search, narration and Offline Downloads. Decide who should be an Android admin.
**Success:** both PRs are on master with CI green.

Then, for the next session, two Android problems found by the screen tests (PR #5):

- Nobody can open Cost Analytics: it needs an admin profile, and nothing in the app creates a profile.
- In Add Vehicle, the keyboard covers Save and Cancel until it is closed (`VehicleManagerScreen.kt`).

The Android app has no Central API client yet, so shared stories, photos and moderation can't be tested there.

## Blockers (owner)

1. Rotate the two exposed Google API keys. They are gone from the current files but remain in public git history.
2. Run `bash Server/infra/setup-azure.sh` on a Mac. It now also asks whether to create photo storage (roughly $0.02 per GB a month). Then run Actions → **Deploy Central API**, make the `central-api` GHCR package public, and connect the app (Drive → Server).
3. Road-test Drive A→B on a device.

## Claims

| Task | Branch | Who | Claimed (UTC) | Expires (UTC) |
|---|---|---|---|---|
