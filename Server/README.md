# Central API

A small Vapor service shared by the owner's prototype apps. It holds one account per person across all of them, an XP ledger, and per-app features. The first app is AI Road Trip Tours (`/roadtrip/v1`): it uses the service for the **shared story cache** and for **community details** with reviews, moderator verification and XP. The design is in [docs/features/COMMUNITY_DETAILS.md](../docs/features/COMMUNITY_DETAILS.md).

The service stays deliberately small: one container, one database, bearer tokens, and a single static HTML console at `/`. When another prototype needs the service, give it its own route group (`/<app>/v1`) and table prefix (`<app>_`) and reuse the users and XP.

## Cost: target under $20/month, expected about $0 extra

| Piece | Where | Extra monthly cost |
|---|---|---|
| Database | A new `prototypes` database with its own `central_api` login on the **existing** vending-platform PostgreSQL flexible server (Burstable B1ms) | $0: the server is already paid for (about $15–16/month, covered by vending) |
| API container | Azure Container Apps in the **existing** environment, scale-to-zero, 0.25 vCPU / 0.5 GiB, max 1 replica | About $0: with light use it stays inside the monthly free grant (180k vCPU-seconds, 360k GiB-seconds, 2M requests) |
| Container image | GitHub Container Registry (`ghcr.io/prodataman/central-api`) | $0 for a public package |
| AI stories (optional) | xAI from the server, capped by `AI_DAILY_LIMIT` (default 100 calls/day) | Pay per use. Each place is written once and then shared, so this only grows with new places |

The trade-off of scale-to-zero is that the first request after the service has been idle takes a few seconds to start the container (the app waits up to 45 seconds). If that becomes annoying, `--min-replicas 1` costs roughly $10–15/month at this size.

Isolation from vending production: a separate database and a separate login that can only connect to `prototypes`; max 10 connections and a pool of 1 per event loop, so it can't starve the vending API of connections. Nothing in the vending repo or its workflow changes.

## Run locally (no Postgres needed)

```sh
cd Server
swift run CentralAPI serve           # SQLite file central.sqlite, http://127.0.0.1:8080
open http://127.0.0.1:8080           # community console
swift test                           # 10 tests: rules plus API flows on in-memory SQLite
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
Your user id appears at `GET /v1/me` (the console shows your name and role).

## Configuration (environment variables)

`DB_HOST`, `DB_PORT` (5432), `DB_USER`, `DB_PASSWORD`, `DB_NAME`, `DB_TLS` (`require` or `disable`). Without `DB_HOST` the service uses SQLite (`SQLITE_PATH`).
`ADMIN_API_KEY`, `REGISTRATION_KEY`, `XAI_API_KEY`, `XAI_MODEL` (default `grok-4`; a smaller model cuts cost), `AI_DAILY_LIMIT` (100), `AUTO_MIGRATE` (`true`).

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
| `GET /v1/admin/stats`, `GET /v1/admin/users`, `POST /v1/admin/users/:id/role` | Admin (`X-Admin-Key` or an admin user) |

The rules (thresholds, weights, XP amounts) live in `Sources/CentralCore/CommunityRules.swift`, with no Vapor code in that file.
