# 2026-12-29 · Use the shared PostgreSQL server · complete

- Branch `infra/shared-postgres`, from `master`. Claude Code (Opus 5.6).
- **Owner decision (2026-12-29):** all projects share one PostgreSQL server, each with its own database and login.
- **Why:** the vending server this API was going to use, `swift-vending-db-production`, isn't in the Azure subscription.
- **Changed:** the deploy workflow reads the server address from the repository variable `SHARED_DB_HOST`. `Server/infra/setup-azure.sh` no longer creates the database or its login; `infra/shared-postgres.sh` in the vending repository does. README and CONTEXT.md updated.
- **Next (owner):** create or choose a Container Apps environment, run `Server/infra/setup-azure.sh`, then the "Deploy Central API" workflow.
