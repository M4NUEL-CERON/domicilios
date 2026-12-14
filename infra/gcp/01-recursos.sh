#!/usr/bin/env bash
# Step 1: every resource the demo needs, each at its cheapest setting. Run 00 first.
set -euo pipefail
source "$(dirname "$0")/config.sh"
gcloud config set project "$PROJECT_ID"

gcloud services enable run.googleapis.com sqladmin.googleapis.com secretmanager.googleapis.com \
  pubsub.googleapis.com artifactregistry.googleapis.com iamcredentials.googleapis.com \
  firebasehosting.googleapis.com cloudresourcemanager.googleapis.com

# --- Docker images: keep only the 2 newest (0.5 GB of storage is free) ---
gcloud artifacts repositories create domicilios --repository-format=docker --location="$REGION"
cat > /tmp/limpieza-imagenes.json <<'JSON'
[
  {"name": "borrar-viejas", "action": {"type": "Delete"}, "condition": {"olderThan": "1d"}},
  {"name": "guardar-2", "action": {"type": "Keep"}, "mostRecentVersions": {"keepCount": 2}}
]
JSON
gcloud artifacts repositories set-cleanup-policies domicilios --location="$REGION" \
  --policy=/tmp/limpieza-imagenes.json --no-dry-run

# --- Cloud SQL: smallest shared-core instance, HDD, one zone, no backups (a demo, not production) ---
gcloud sql instances create "$DB_INSTANCE" --region="$REGION" \
  --database-version=POSTGRES_17 --edition=ENTERPRISE --tier=db-f1-micro \
  --storage-type=HDD --storage-size=10 --no-storage-auto-increase \
  --availability-type=zonal --no-backup
gcloud sql databases create pedidos --instance="$DB_INSTANCE"

# --- Secrets: random values generated here, written straight into Secret Manager, never printed ---
DB_PASSWORD="$(openssl rand -base64 24 | tr -d '\n/+=')"
gcloud sql users create pedidos --instance="$DB_INSTANCE" --password="$DB_PASSWORD"
printf '%s' "$DB_PASSWORD" | gcloud secrets create db-password --data-file=-
unset DB_PASSWORD
openssl rand -base64 32 | tr -d '\n' | gcloud secrets create jwt-secret --data-file=-

# --- Pub/Sub: the topic, plus a subscription only to read the events during the demo ---
gcloud pubsub topics create pedidos-eventos
gcloud pubsub subscriptions create pedidos-eventos-demo --topic=pedidos-eventos \
  --enable-message-ordering --message-retention-duration=1d --expiration-period=31d

# --- Identity of the running service: only what it uses ---
gcloud iam service-accounts create pedidos-run --display-name="pedidos-service en Cloud Run"
gcloud projects add-iam-policy-binding "$PROJECT_ID" --member="serviceAccount:$RUN_SA" \
  --role=roles/cloudsql.client --condition=None
gcloud pubsub topics add-iam-policy-binding pedidos-eventos --member="serviceAccount:$RUN_SA" \
  --role=roles/pubsub.publisher
for secreto in db-password jwt-secret; do
  gcloud secrets add-iam-policy-binding "$secreto" --member="serviceAccount:$RUN_SA" \
    --role=roles/secretmanager.secretAccessor
done

# --- Identity GitHub Actions uses to deploy (no JSON key: Workload Identity Federation) ---
gcloud iam service-accounts create github-deployer --display-name="Deploy desde GitHub Actions"
# run.admin (not run.developer) because the deploy also makes the service public (--allow-unauthenticated)
for rol in roles/run.admin roles/artifactregistry.writer roles/firebasehosting.admin; do
  gcloud projects add-iam-policy-binding "$PROJECT_ID" --member="serviceAccount:$DEPLOY_SA" \
    --role="$rol" --condition=None
done
# lets the deployer start Cloud Run with the runtime identity, and nothing else
gcloud iam service-accounts add-iam-policy-binding "$RUN_SA" --member="serviceAccount:$DEPLOY_SA" \
  --role=roles/iam.serviceAccountUser

PROJECT_NUMBER="$(gcloud projects describe "$PROJECT_ID" --format='value(projectNumber)')"
gcloud iam workload-identity-pools create github --location=global --display-name="GitHub Actions"
# only workflows of this repository, on main, can get a token
gcloud iam workload-identity-pools providers create-oidc domicilios --location=global \
  --workload-identity-pool=github --issuer-uri="https://token.actions.githubusercontent.com" \
  --attribute-mapping="google.subject=assertion.sub,attribute.repository=assertion.repository,attribute.ref=assertion.ref" \
  --attribute-condition="assertion.repository == '$GITHUB_REPO' && assertion.ref == 'refs/heads/main'"
gcloud iam service-accounts add-iam-policy-binding "$DEPLOY_SA" --role=roles/iam.workloadIdentityUser \
  --member="principalSet://iam.googleapis.com/projects/$PROJECT_NUMBER/locations/global/workloadIdentityPools/github/attribute.repository/$GITHUB_REPO"

echo
echo "Listo. Falta: firebase projects:addfirebase $PROJECT_ID  (acepta los términos de Firebase)"
echo "y luego 02-variables-github.sh para que el deploy automático se active."
