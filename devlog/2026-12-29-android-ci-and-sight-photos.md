# 2026-12-29 · Merge the PR stack, Android backup and CI, sight photos · complete (PRs #5 and #6 not merged)

- Claude (Opus 5.6), laptop session, from master 1bf1c88. Dates are UTC.
- Goal: the owner asked to back up the laptop's Android work, add Android CI, merge PRs #1 to #4 in order and continue with photo upload.
- Merged #1, #2, #3 and #4 with merge commits. Master is at 2ac51b3 before this entry.
- PR #5 (`feature/android-usage-tracking`): the uncommitted Android work, merged with master. Conflicts in the Android README, `POIRepository.kt` and `NavigationServiceImpl.kt` kept the laptop version, because master's only code change there was the same key fix. New `.github/workflows/android-ci.yml` runs the app build and each module's tests as parallel jobs.
  - Fixed three compile errors in `DiscoverViewModel.kt` and `VehicleManagerScreen.kt`.
  - Turned the `domain` tests back on. Tests for three use cases were rewritten, because those classes now only pass calls to a repository or service. `TTSServiceTest` became `AndroidTTSServiceTest` in `data`, because the class it tested is gone. Three other tests had outdated expectations.
- PR #6 (`feature/sight-photos`): see its description and `Server/README.md`. Decisions: photos stay private until a moderator approves them, file metadata is stripped on the server, and production uploads are off until storage is configured.
- Checks: listed in STATE.md. Not run: anything on a device or emulator, real Azure storage.
- Next: see STATE.md.
