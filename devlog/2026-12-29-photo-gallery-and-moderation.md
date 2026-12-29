# 2026-12-29 · Photo gallery and moderator screens · complete (PR #7 not merged)

- Branch `feature/photo-gallery` from `feature/sight-photos` 5ebdf4f (PR #6, still open); Claude (Opus 5.6), laptop session.
- Goal: the owner asked for the photo gallery and the moderator screen, so uploaded photos can be seen and checked.
- iOS: `SightPhotoViews.swift` (gallery per sight, full-size view with report or remove, Your photos, Photos to check), a photo button on each sight in the Drive list, and links under Server settings. Photos are downsized and kept in a memory cache that is cleared on sign-out.
- Server: the photo moderation queue returns the place's coordinates, report count and reasons. `isMine` tells the app what it can remove. Moderator notes go only to the author. The capture location is still never returned.
- Web console: a Photos to check queue. Also fixed an existing hole: source links in submitted details could be `javascript:` links; now only http and https links are clickable.
- Decisions: Approve unlocks only after the image has loaded. Rejecting needs a reason and a confirmation, because it deletes the image.
- Checks: 19 server tests on Linux. The console was driven in Chrome against a local server (load, cancel, reject, approve, reported photo, script injection). iOS build and tests: see CI on PR #7.
- Not checked: the iOS screens on a device or simulator by hand. There are no automated tests for them.
- Android impact: none yet. Android has no Central API client, so it has neither upload nor gallery.
- Next: see STATE.md.
