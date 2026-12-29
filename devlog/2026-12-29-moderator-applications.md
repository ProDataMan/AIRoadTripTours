# 2026-12-29 · Moderator applications · complete, not tried on a device

- Branch `feature/moderator-applications`, based on `feature/photo-gallery` (PR #7). Claude (Opus 5.6), laptop session.
- Goal: travelers can apply to be community moderators, and the owner decides. Owner decisions: start with a founding period (7-day-old account, no strikes, quiz); the owner audits every check during 30 days of probation. [Design](../docs/superpowers/specs/2026-12-29-moderator-applications-design.md), which also lists the calls the owner did not discuss.

## Changes

- `Server/Sources/CentralCore/ModeratorRules.swift`: both eligibility bars, guidelines, quiz and scoring.
- `Server/Sources/CentralAPI/Apps/RoadTrip/RoadTripModerators.swift`: three new tables, applying, quiz, decisions, probation and audits. `verify`, `moderate` and the admin role command report to it.
- `Server/Public/index.html`: Moderator applications and Probation checks, for admins only.
- iOS: `ModeratorProgramView.swift` (checklist, quiz, application, status, stepping down), client methods, a link under Drive → Server.
- `server-deploy.yml`: `CENTRAL_MODERATOR_FOUNDING_PERIOD` repository variable, default `true`.

## Checks

- Server, on the laptop: all 30 tests pass, 11 of them new.
- Console, in Chrome against a real local server: apply, decline (cancel and confirm), approve, audit a photo, mark it wrong (it returned to the photo queue), confirm after probation. HTML in applicants' text was shown as text. No script errors.
- iOS: syntax check only on the laptop. The build and tests run in CI; see the pull request.
- Not run: the iOS screens on a simulator or device, the place search, the new tables on Postgres.

## Open

- Android has no moderator, photo or community screens yet, so nothing was ported.
- Rejected photos are deleted at once, so the owner audits them by caption and reason only.
- Strikes are checked, but nothing gives them yet.

## Next action

Owner: apply from a second account in the simulator, then decide in the console. Success: the applicant sees the answer in the app. Then build the "that's wrong" button during narration (`NowPlaying` needs a detail id; the `report` endpoint exists).
