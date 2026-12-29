# AI Road Trip Tours · current state

Replaced at every checkpoint (on `chore/handoff-standard` until the PR stack merges, then on master only). History is in [devlog/](devlog/). Workflow and claims rules: [AGENTS.md](AGENTS.md).

**Updated:** 2026-12-28 by Claude (Opus 5.6, laptop session)

## Where things stand

- **master** is still at 1bf1c88 (June 2026 code). All December work is in a stack of open PRs, each based on the one before: #1 `docs/handoff-context-management` → #2 `feature/drive-by-tour` → #3 `feature/central-api` → `chore/handoff-standard` (this layout; no PR yet).
- **#2** adds the Drive A→B tab: sights visible from the road, saved stories, live intro and outro.
- **#3** adds `Server/`, the Vapor Central API (accounts, XP, shared stories, community details), and connects the iOS Drive tab to it. Not deployed.
- **Unpushed Android work** sits uncommitted on master on the owner's laptop: 61 changed or deleted files and 14 new paths (API usage tracking, vehicle manager, offline downloads, narration planner). It has not been reviewed or tested in this session. It touches 7 files that PR #1 also changes, including `POIRepository.kt`, `NavigationServiceImpl.kt` and the Android README, so expect to reconcile those.

## Verified vs not

- Verified in CI on 902dfbf (PR #3): 10 server tests, Docker build with `/health` check, 131 Core and 5 Services iOS tests, iOS app build.
- Not verified: any Android build or test, real MapKit/Wikipedia results, audio and GPS on a device, the server against Azure Postgres, the iOS app against a live server.

## Next action

Save the laptop's Android work: on the laptop, create a branch from master, run `bash Scripts/secret-scan.sh` (from this branch) and `cd AIRoadTripToursAndroid && ./gradlew assembleDebug test`, then commit and push with a draft PR.
The scan will flag the shared Xcode scheme until PR #1 merges; that key is already public.
**Success:** the branch is on GitHub and the build and test results are recorded.

Then merge the PR stack in order, and continue with photo upload for sights (start at `Server/Sources/CentralAPI/Apps/` and [COMMUNITY_DETAILS.md](docs/features/COMMUNITY_DETAILS.md)), the moderator application flow, and the "that's wrong" button during narration.

## Blockers (owner)

1. Rotate the two exposed Google API keys. They remain in git history, and one is still in files on master until PR #1 merges.
2. Run `bash Server/infra/setup-azure.sh` on a Mac, then Actions → **Deploy Central API**, make the `central-api` GHCR package public, and connect the app (Drive → Server).
3. Road-test Drive A→B on a device.

## Claims

| Task | Branch | Who | Claimed (UTC) | Expires (UTC) |
|---|---|---|---|---|
| | | | | |
