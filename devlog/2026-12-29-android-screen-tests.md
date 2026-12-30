# 2026-12-29 · Android screen tests on an emulator · complete (PR #5 not merged)

- Claude (Opus 5.6), laptop session, from 3ac2700 on `feature/android-usage-tracking`. Dates are UTC.
- Goal: the owner asked for emulator tests in CI that open the Android app's main screens without real API keys.
- Added `MainScreensTest` (9 tests), `run-screen-tests.sh` and the `screen-tests` CI job. The script turns the emulator's network off and refuses to run on a phone, because the tests clear the app's data. Each test starts with fresh data (Android Test Orchestrator).
- `TestEntryPoint.kt` is in debug builds only. It lets the tests put an admin profile in place.
- Removed the README's known issue about three domain tests; it was fixed earlier in this PR.
- Checks: all 9 passed on a local API 34 emulator. For CI, see the PR.
- The first CI run found a real bug, now fixed: settings could be lost when the screen closed before the save finished. Saving interests closes the screen at once, and on CI's slower emulator that cancelled the write. `SettingsViewModel` now finishes a started save. Reproduced locally with a 1.5 s delay in the write: failed without the fix, passed with it.
- Findings, not fixed:
  - Nobody can open Cost Analytics. It needs an admin profile, and nothing in the app creates a profile.
  - In Add Vehicle, the keyboard covers Save and Cancel until it is closed (seen on a 1080x2400 emulator). The dialog window pans instead of resizing, so making the form scroll does not help.
- Not covered: real search results, maps, narration, audio, a moving GPS position, a physical phone.
- Next: see STATE.md on master.
