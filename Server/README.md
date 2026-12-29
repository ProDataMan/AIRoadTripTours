# Central API

A small Vapor service shared by the owner's prototype apps. It holds one account per person across all of them, an XP ledger, and per-app features. The first app is AI Road Trip Tours (`/roadtrip/v1`): it uses the service for the **shared story cache** and for **community details** with reviews, moderator verification and XP. The design is in [docs/features/COMMUNITY_DETAILS.md](../docs/features/COMMUNITY_DETAILS.md).

The service stays deliberately small: one container, one database, bearer tokens, and a single static HTML console at `/`. When another prototype needs the service, give it its own route group (`/<app>/v1`) and table prefix (`<app>_`) and reuse the users and XP.

## Cost: target under $20/month, expected about $0 extra

| Piece | Where | Extra monthly cost |
|---|---|---|
| Database | A new `prototypes` database with its own `central_api` login on the **existing** vending-platform PostgreSQL flexible server (Burstable B1ms) | $0: the server is already paid for (about $15–16/month, covered by vending) |
| API container | Azure Container Apps in the **existing** environment, scale-to-zero, 0.25 vCPU / 0.5 GiB, max 1 replica | About $0: with light use it stays inside the monthly free grant (180k vCPU-seconds, 360k GiB-seconds, 2M requests) |
| Container image | GitHub Container Registry (`ghcr.io/prodataman/central-api`) | $0 for a public package |
| Sight photos (optional) | A private container in a small Standard_LRS storage account, created only if you say yes in `setup-azure.sh` | Pennies: roughly $0.02 per GB. Photos are at most 5 MB, 20 per person per day |
| AI stories (optional) | xAI from the server, capped by `AI_DAILY_LIMIT` (default 100 calls/day) | Pay per use. Each place is written once and then shared, so this only grows with new places |

The trade-off of scale-to-zero is that the first request after the service has been idle takes a few seconds to start the container (the app waits up to 45 seconds). If that becomes annoying, `--min-replicas 1` costs roughly $10–15/month at this size.

Isolation from vending production: a separate database and a separate login that can only connect to `prototypes`; max 10 connections and a pool of 1 per event loop, so it can't starve the vending API of connections. Nothing in the vending repo or its workflow changes.

## Run locally (no Postgres needed)

```sh
cd Server
swift run CentralAPI serve           # SQLite file central.sqlite, http://127.0.0.1:8080
open http://127.0.0.1:8080           # community console
swift test                           # 18 tests: rules plus API flows on in-memory SQLite
```

On Ubuntu, if the build stops with `'memory' file not found`, clang picked a GCC version without C++ headers. Install the matching `libstdc++-<version>-dev`, or point at the version that has them:

```sh
G=/usr/lib/gcc/x86_64-linux-gnu/11
swift test -Xcc --gcc-install-dir=$G -Xcxx --gcc-install-dir=$G -Xlinker -L$G
```

To try it with the iOS app in the simulator, open the Drive tab, tap **Server** (top right) and enter `http://127.0.0.1:8080` with any display name.

## Deploy to Azure (one time, then one click)

1. On your Mac, with `az login` and `gh auth login` done, run `bash Server/infra/setup-azure.sh`. It:
   - lists your Postgres servers and Container Apps environments;
   - creates the `prototypes` database and the `central_api` login;
   - stores `CENTRAL_DB_PASSWORD`, `CENTRAL_ADMIN_API_KEY` and `CENTRAL_REGISTRATION_KEY` as GitHub secrets;
   - prints the admin and registration keys. Save them in your password manager.
2. Make sure `AZURE_CREDENTIALS` is set on this repo (the same service principal JSON as the vending repo). Optionally set `XAI_API_KEY`.
3. In GitHub, go to **Actions → Deploy Central API → Run workflow**. The defaults are `vending-platform-rg`, `swift-vending-env-production` and `swift-vending-db-production…`. Change them if `setup-azure.sh` listed different names. The run prints the URL and checks `/health`.
4. After the first run, check that the `central-api` package on GitHub (Packages) is **public**, so Azure can pull it without credentials.
5. In the app, open Drive → Server, then enter the URL, your name and the registration key.

Make yourself admin or moderator:
```sh
curl -X POST https://<url>/v1/admin/users/<your-user-id>/role -H "X-Admin-Key: <admin key>" \
  -H "Content-Type: application/json" -d '{"role":"admin"}'
```
After that, travelers apply in the app (Drive → Server → Become a moderator), and you decide in the web console, signed in with an admin account.

Your user id appears at `GET /v1/me` (the console shows your name and role).

## Configuration (environment variables)

`DB_HOST`, `DB_PORT` (5432), `DB_USER`, `DB_PASSWORD`, `DB_NAME`, `DB_TLS` (`require` or `disable`). Without `DB_HOST` the service uses SQLite (`SQLITE_PATH`).
`ADMIN_API_KEY`, `REGISTRATION_KEY`, `XAI_API_KEY`, `XAI_MODEL` (default `grok-4`; a smaller model cuts cost), `AI_DAILY_LIMIT` (100), `AUTO_MIGRATE` (`true`).
`MODERATOR_FOUNDING_PERIOD` (`true`): while it's on, a 7-day-old account with no strikes and a passed quiz can apply to moderate. `false` asks for the full bar in `ModeratorRules.swift`. To change it on Azure, set the repository variable `CENTRAL_MODERATOR_FOUNDING_PERIOD` and run the deploy workflow.
`PHOTO_CONTAINER_SAS_URL` (private Azure Blob container) or `PHOTO_DIR` (a folder) turns on sight photos. In production, uploads answer 503 until one is set. In development, photos go to `Server/photos/` (ignored by git). The SAS from `setup-azure.sh` lasts a year; run the script again and redeploy to renew it.

## API

All routes except `/health` and `POST /v1/users` need `Authorization: Bearer <token>`.

| Method and path | What it does |
|---|---|
| `POST /v1/users` `{displayName}` (+ `X-Registration-Key`) | Create an account. Returns the user and a token, shown once |
| `GET /v1/me`, `PATCH /v1/me`, `GET /v1/me/xp` | Account, home area, XP history |
| `GET /roadtrip/v1/stories/match?name&lat&lon` | Saved story for a place, or 404 |
| `POST /roadtrip/v1/stories/resolve` `{name, latitude, longitude, category, description?, wikipediaTitle?}` | Saved story, or one written now (Wikipedia, plus xAI if configured) and saved for everyone |
| `PUT /roadtrip/v1/stories` | Save a story written on a device. It never replaces a better source |
| `POST /roadtrip/v1/stories/:id/plays` | Count a play |
| `POST /roadtrip/v1/details` `{placeName, latitude, longitude, text, kind: detail or correction, sourceURL?}` | Submit a detail (+2 XP) |
| `GET /roadtrip/v1/details/for-place?name&lat&lon` | Up to 2 approved details to speak, rotated by play count |
| `GET /roadtrip/v1/details/review-queue?lat&lon` | Details you can review, nearest first |
| `POST /roadtrip/v1/details/:id/reviews` `{accuracy, usefulness, writing, interest?, unsafe?, outdated?, duplicate?, visited?}` | Review (+2 XP, +1 if it matches the final outcome) |
| `GET /roadtrip/v1/details/moderation-queue` | Moderators: details waiting for verification, plus paused ones |
| `POST /roadtrip/v1/details/:id/verify` `{approved, sourceChecked?, note?}` | Moderators: verify (+5, or +10 with a source) |
| `POST /roadtrip/v1/details/:id/report` | Listener "that's wrong". 3 reports pause the detail |
| `POST /roadtrip/v1/details/:id/played` | Count a narration. The author gets +10 on the first play and +1 per 100 plays |
| `POST /roadtrip/v1/photos?placeName&lat&lon&licenseVersion=1` (+ `caption`, `capturedLat`, `capturedLon`, `heading`, `takenAt`, `setting`, `device`) | Upload a photo; the body is the JPEG. Metadata inside the file is removed. Private until a moderator approves it |
| `GET /roadtrip/v1/photos/for-place?name&lat&lon`, `GET …/photos/mine` | Approved photos of a place; your own uploads |
| `GET /roadtrip/v1/photos/:id/image` | The JPEG. Unapproved photos are visible only to their author and moderators |
| `GET /roadtrip/v1/photos/moderation-queue`, `POST …/photos/:id/moderate` `{approved, note?}` | Moderators: check photos for faces, license plates, wrong places and safety (+5). The queue includes the place's coordinates and any report reasons. The author sees the note. The author gets +5 on approval. Rejecting deletes the image |
| `POST /roadtrip/v1/photos/:id/report`, `DELETE …/photos/:id` | 3 reports hide a photo until it's checked again; authors can remove their own |
| `GET /roadtrip/v1/moderators/program` | Applying to moderate: what's met, the guidelines, the quiz (without answers) and your application |
| `POST /roadtrip/v1/moderators/quiz` `{version, answers}` | Marked by the server: 7 of 8 passes, one try per 24 hours |
| `POST /roadtrip/v1/moderators/applications` `{motivation, homeAreaName, homeLatitude, homeLongitude, connections?}`, `POST …/moderators/step-down` | Apply; stop being a moderator |
| `GET /roadtrip/v1/moderators/applications`, `POST …/applications/:id/decision` `{approved, note?}`, `POST …/applications/:id/probation` `{action: confirm, extend or remove, note?}` | Admin: decide, then end or extend the 30-day probation |
| `GET /roadtrip/v1/moderators/audits`, `POST …/audits/:id` `{correct, note?}` | Admin: mark what moderators on probation decided. A wrong approval goes back to the queue |
| `GET /v1/admin/stats`, `GET /v1/admin/users`, `POST /v1/admin/users/:id/role` | Admin (`X-Admin-Key` or an admin user) |

The rules (thresholds, weights, XP amounts) live in `Sources/CentralCore/CommunityRules.swift`, and the moderator bar and quiz in `ModeratorRules.swift`, with no Vapor code in either file.
