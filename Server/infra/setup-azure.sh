#!/usr/bin/env bash
# One-time setup for the Central API on the owner's existing Azure resources. Run it on your Mac.
#
# What it does (nothing here creates a paid resource):
#   1. Lists the Container Apps environments the API can run in.
#   2. Generates the API secrets and stores them as GitHub Actions secrets for the deploy workflow.
#
# The database `prototypes` is on the PostgreSQL server all projects share. That server, its logins and
# CENTRAL_DB_PASSWORD are managed only by infra/shared-postgres.sh in ProDataMan/SwiftVendingManagementServer.
#
# Needs: az (logged in: `az login`), gh (logged in) and openssl.
#
# Usage: bash Server/infra/setup-azure.sh [resource-group-of-the-container-environment]
set -euo pipefail

RG="${1:-vending-platform-rg}"
REPO="ProDataMan/AIRoadTripTours"

command -v az >/dev/null || { echo "Install the Azure CLI first."; exit 1; }
command -v gh >/dev/null || { echo "Install the GitHub CLI first."; exit 1; }

for name in CENTRAL_DB_PASSWORD SHARED_DB_HOST; do
  { gh secret list -R "$REPO"; gh variable list -R "$REPO"; } | grep "^$name" >/dev/null \
    || { echo "$name is not set on $REPO. Run infra/shared-postgres.sh login prototypes $REPO CENTRAL_DB_PASSWORD in the vending repository."; exit 1; }
done

echo "== Container Apps environments in $RG"
az containerapp env list -g "$RG" --query "[].{name:name, location:location}" -o table

ADMIN_KEY=$(openssl rand -hex 24)
REG_KEY=$(openssl rand -hex 12)

echo "== Storing GitHub Actions secrets in $REPO"
gh secret set CENTRAL_ADMIN_API_KEY -R "$REPO" --body "$ADMIN_KEY"
gh secret set CENTRAL_REGISTRATION_KEY -R "$REPO" --body "$REG_KEY"
if ! gh secret list -R "$REPO" | grep -q '^AZURE_CREDENTIALS'; then
  echo "!! AZURE_CREDENTIALS is not set on $REPO. Reuse the vending platform's service principal JSON:"
  echo "   gh secret set AZURE_CREDENTIALS -R $REPO < path/to/azure-credentials.json"
fi
echo "Optional: gh secret set XAI_API_KEY -R $REPO   (lets the server write AI stories; otherwise Wikipedia only)"

cat <<EOF

Done. Keep these somewhere safe (password manager). They are not printed anywhere else:
  Admin API key (X-Admin-Key header): $ADMIN_KEY
  Registration key (to create accounts): $REG_KEY

Next: GitHub → Actions → "Deploy Central API" → Run workflow (defaults match the vending platform's resources).
If the resource names differ, type yours into the workflow inputs.
EOF
