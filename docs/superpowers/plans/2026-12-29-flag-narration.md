# Flag Narration Implementation Plan

**Goal:** One-tap flagging of wrong narration in the iOS Drive tab.
**Architecture:** A pure `NarrationFlagList` in Core holds every rule (dedupe, undo, what to send, what to mute). `DriveTourSession` owns timing, storage and sending; the views only show state.
**Spec:** [2026-12-29-flag-narration-design.md](../specs/2026-12-29-flag-narration-design.md) · **Execution:** native, one session.

- [x] **Core:** `NarrationFlags.swift` (`NarrationFlagTarget`, `NarrationFlag`, `NarrationFlagList`), `DriveByNarrationComposer.communitySegments`; tests in `NarrationFlagTests.swift`
- [x] **Session:** play details one by one, set and expire the target, `flagCurrent()`, `undoFlag()`, `sendFlagReports()`
- [x] **Views:** button and Undo in Now playing, `FlaggedStoriesSection`, the heard text in the correction form
- [x] **Docs:** COMMUNITY_DETAILS, devlog

**Review focus:** Undo in the last moment; the same thing flagged twice; the app closed inside the 5 seconds; no signal; a stop that is skipped mid-sentence.
