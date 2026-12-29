#!/usr/bin/env bash
# One-time setup for the Central API on the owner's existing Azure resources. Run it on your Mac.
#
# What it does (nothing here creates a paid resource, except photo storage, which it asks about first):
#   1. Finds the existing PostgreSQL flexible server and Container Apps environment (shared with the vending platform).
#   2. Creates a separate database `prototypes` and a login `central_api` that can only use that database.
#   3. Generates the API secrets and stores them as GitHub Actions secrets for the deploy workflow.
#
# Needs: az (logged in: `az login`), gh (logged in), psql (brew install libpq && brew link --force libpq),
# openssl. The Postgres admin password for the existing server (from your password manager / Key Vault).
#
# Usage: bash Server/infra/setup-azure.sh [resource-group] [postgres-server-name]
set -euo pipefail

RG="${1:-vending-platform-rg}"
PG_SERVER="${2:-}"
REPO="ProDataMan/AIRoadTripTours"
DB_NAME="prototypes"
DB_USER="central_api"

command -v az >/dev/null || { echo "Install the Azure CLI first."; exit 1; }
command -v gh >/dev/null || { echo "Install the GitHub CLI first."; exit 1; }
command -v psql >/dev/null || { echo "Install psql first: brew install libpq && brew link --force libpq"; exit 1; }

echo "== PostgreSQL servers in $RG"
az postgres flexible-server list -g "$RG" --query "[].{name:name, sku:sku.name, version:version, state:state}" -o table
if [ -z "$PG_SERVER" ]; then
  PG_SERVER=$(az postgres flexible-server list -g "$RG" --query "[0].name" -o tsv)
  read -r -p "Use server '$PG_SERVER'? [Enter = yes, or type another name] " answer
  PG_SERVER="${answer:-$PG_SERVER}"
fi
PG_HOST="$PG_SERVER.postgres.database.azure.com"
PG_ADMIN=$(az postgres flexible-server show -g "$RG" -n "$PG_SERVER" --query administratorLogin -o tsv)

echo "== Container Apps environments in $RG"
az containerapp env list -g "$RG" --query "[].{name:name, location:location}" -o table

read -r -s -p "Postgres admin password for $PG_ADMIN@$PG_SERVER: " PG_ADMIN_PASSWORD; echo

DB_PASSWORD=$(openssl rand -base64 30 | tr -d '/+=' | cut -c1-32)
ADMIN_KEY=$(openssl rand -hex 24)
REG_KEY=$(openssl rand -hex 12)

echo "== Creating database $DB_NAME (no extra cost: it shares the existing server)"
az postgres flexible-server db create -g "$RG" -s "$PG_SERVER" -d "$DB_NAME" --output none 2>/dev/null \
  || echo "   (database already exists)"

echo "== Creating login $DB_USER limited to $DB_NAME"
PGPASSWORD="$PG_ADMIN_PASSWORD" psql "host=$PG_HOST port=5432 dbname=postgres user=$PG_ADMIN sslmode=require" -v ON_ERROR_STOP=1 <<SQL
DO \$\$
BEGIN
  IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = '$DB_USER') THEN
    CREATE ROLE $DB_USER LOGIN PASSWORD '$DB_PASSWORD' CONNECTION LIMIT 10;
  ELSE
    ALTER ROLE $DB_USER WITH LOGIN PASSWORD '$DB_PASSWORD' CONNECTION LIMIT 10;
  END IF;
END
\$\$;
GRANT $DB_USER TO $PG_ADMIN;
ALTER DATABASE $DB_NAME OWNER TO $DB_USER;
REVOKE CONNECT ON DATABASE $DB_NAME FROM PUBLIC;
GRANT CONNECT ON DATABASE $DB_NAME TO $DB_USER;
SQL

echo "== Checking the new login"
PGPASSWORD="$DB_PASSWORD" psql "host=$PG_HOST port=5432 dbname=$DB_NAME user=$DB_USER sslmode=require" -c "select current_user, current_database();"

# Photos are optional, and the only step here that creates a new billable resource.
PHOTO_URL=""
echo "== Photo storage (optional)"
echo "   Creates a Standard_LRS storage account: roughly \$0.02 per GB each month plus tiny per-request charges."
read -r -p "Set up photo storage now? [y/N] " answer
if [[ "$answer" =~ ^[Yy]$ ]]; then
  STORAGE=$(az storage account list -g "$RG" --query "[?tags.app=='roadtrip-photos'].name | [0]" -o tsv)
  if [ -z "$STORAGE" ]; then
    STORAGE="roadtripphotos$(openssl rand -hex 4)"
    az storage account create -g "$RG" -n "$STORAGE" --sku Standard_LRS --kind StorageV2 --https-only true \
      --min-tls-version TLS1_2 --allow-blob-public-access false --tags app=roadtrip-photos --output none
  fi
  STORAGE_KEY=$(az storage account keys list -g "$RG" -n "$STORAGE" --query "[0].value" -o tsv)
  AZURE_STORAGE_KEY="$STORAGE_KEY" az storage container create --account-name "$STORAGE" -n photos --output none
  # Access to this one container only. It expires in a year: run this script again to renew it.
  EXPIRY=$(date -u -v+1y +%Y-%m-%dT%H:%MZ 2>/dev/null || date -u -d '+1 year' +%Y-%m-%dT%H:%MZ)
  SAS=$(AZURE_STORAGE_KEY="$STORAGE_KEY" az storage container generate-sas --account-name "$STORAGE" -n photos \
    --permissions rcwd --expiry "$EXPIRY" --https-only -o tsv)
  PHOTO_URL="https://$STORAGE.blob.core.windows.net/photos?$SAS"
  echo "   Photos go to $STORAGE/photos. Access expires $EXPIRY."
fi

echo "== Storing GitHub Actions secrets in $REPO"
[ -z "$PHOTO_URL" ] || gh secret set CENTRAL_PHOTO_CONTAINER_SAS_URL -R "$REPO" --body "$PHOTO_URL"
gh secret set CENTRAL_DB_PASSWORD -R "$REPO" --body "$DB_PASSWORD"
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
  Database: $DB_USER@$PG_HOST/$DB_NAME

Next: GitHub → Actions → "Deploy Central API" → Run workflow (defaults match the vending platform's resources).
If the resource names differ, type yours into the workflow inputs.
EOF
