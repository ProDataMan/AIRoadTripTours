# Moderator Applications Implementation Plan

**Goal:** Travelers apply to be moderators in the iOS app; the owner decides and audits in the web console.

**Architecture:** Pure rules (eligibility, quiz, limits) in `CentralCore`; one Fluent/Vapor file for the program, with a single application row carrying the whole lifecycle; existing moderation handlers report each check to it.

**Tech Stack:** Swift 6, Vapor, Fluent (SQLite in tests, Postgres in production), SwiftUI, one static HTML console.

**Spec:** [2026-12-29-moderator-applications-design.md](../specs/2026-12-29-moderator-applications-design.md)

**Execution:** native, in one session.

## Global constraints

Quiz 8 questions, 7 to pass, 24 h retry. Probation and reapply wait 30 days. Founding bar: 7 days, 0 strikes. Full bar: 1,500 XP, 30 days, 0 strikes, 50 decided reviews, 85% agreement. New tables only; no change to existing tables. Quiz answers never leave the server.

## Review focus

1. Two quiz attempts or applications sent at once: only one counts (unique keys).
2. The owner acts twice on one application: the second gets 409.
3. Probation runs past 30 days unattended: checks are still audited.
4. Someone is demoted by the admin command mid-probation: their application closes too.
5. Text from applicants is shown in the console as text, never as HTML.

## Task 1: Rules

Files: `Server/Sources/CentralCore/ModeratorRules.swift`, `Server/Tests/CentralAPITests/ModeratorTests.swift`

- [x] Tests: quiz shape and scoring, both bars at their exact limits
- [x] `ModeratorRules.requirements(_: ModeratorRecord, foundingPeriod: Bool) -> [ModeratorRequirement]`, `ModeratorQuiz.score(_: [Int]) -> Int?`

## Task 2: Applying, deciding, probation, audits

Files: `Server/Sources/CentralAPI/Apps/RoadTrip/RoadTripModerators.swift`; modify `configure.swift`, `AccountController.swift` (`setRole`), `RoadTripCommunityController.swift` (`verify`), `RoadTripPhotos.swift` (`moderate`)

Statuses: `pending`, `declined`, `probation`, `confirmed`, `removed`, `stepped_down`.

| Route under `/roadtrip/v1/moderators` | Who |
|---|---|
| `GET program` | Signed in: checklist, guidelines, quiz, own application |
| `POST quiz` `{version, answers}` | Signed in |
| `POST applications` `{motivation, homeAreaName, homeLatitude, homeLongitude, connections?}` | Signed in and eligible |
| `POST step-down` | Moderators |
| `GET applications`, `POST applications/:id/decision` `{approved, note?}` | Admin |
| `POST applications/:id/probation` `{action: confirm, extend or remove, note?}` | Admin |
| `GET audits`, `POST audits/:id` `{correct, note?}` | Admin |

- [x] API tests for each route, the refusals and the review-focus cases, then the handlers

## Task 3: Web console

`Server/Public/index.html`: applications, probation and audits, shown to admins only. Checked in a browser against a real server.

## Task 4: iOS

`CentralAPIClient.swift` methods, `Sources/AIRoadTripToursApp/ModeratorProgramView.swift`, links in `DriveCommunityViews.swift`. A Services test decodes a response captured from the real server.

## Task 5: Settings and docs

`server-deploy.yml` (repository variable `CENTRAL_MODERATOR_FOUNDING_PERIOD`), `Server/README.md`, `COMMUNITY_DETAILS.md`, devlog.
