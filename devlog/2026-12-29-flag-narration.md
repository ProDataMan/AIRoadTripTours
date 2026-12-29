# 2026-12-29 · "That's wrong" during narration · complete, not tried on a device

- Branch `feature/flag-narration`, based on `feature/moderator-applications` (PR #8). Claude (Opus 5.6), laptop session.
- Goal: a listener flags something wrong with one tap while driving. Owner decision: flagged stories are saved for writing a correction after the drive. [Design](../docs/superpowers/specs/2026-12-29-flag-narration-design.md).

## Changes

- `Sources/AIRoadTripToursCore/DriveBy/NarrationFlags.swift`: the rules for flagging, undo, reporting and muting. `DriveByNarrationComposer.communitySegments` returns one text per detail.
- `DriveTourSession.swift`: details play one at a time, and flags are saved and sent. Also fixed: a cancelled narration could clear the "Now playing" text of the one that replaced it.
- `DriveTourView.swift`, `DriveCommunityViews.swift`: the button, Undo, the "You flagged these" list, and the heard text above the correction form.
- No server changes; it uses the existing `report` endpoint.

## Checks

- Core tests on the laptop (Linux, with a small stand-in for CoreLocation and without `CostMonitoring.swift`): all 138 pass, 7 of them new.
- The app code only had a syntax check on the laptop. The build and tests run in CI; see the pull request.
- Not run: the button on a simulator or device, sending a report from the app to a server, no-signal retry in the app.

## Android

Not ported. The Android app doesn't use the Central API at all, so it has no community details to flag.

## Next action

Owner: in the simulator, connect to a local server, preview a sight, tap "That's wrong" during the story and during a detail. Success: the story appears in the list, and the detail's `report_count` goes up by one after 5 seconds.
