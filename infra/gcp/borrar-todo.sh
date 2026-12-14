#!/usr/bin/env bash
# End of the demo: deletes the whole project, which stops all billing for it at once. Google keeps it
# recoverable for 30 days (gcloud projects undelete), then it is gone. The budget lives on the billing
# account, so it is deleted separately. The GitHub variables go too, so CI stops trying to deploy.
set -euo pipefail
source "$(dirname "$0")/config.sh"

read -r -p "Esto borra el proyecto $PROJECT_ID y todo lo que tiene. Escribe su id para confirmar: " respuesta
[[ "$respuesta" == "$PROJECT_ID" ]] || { echo "Cancelado"; exit 1; }

for v in GCP_PROJECT_ID GCP_REGION GCP_WIF_PROVIDER GCP_DEPLOY_SA; do
  gh variable delete "$v" --repo "$GITHUB_REPO" || true
done
for budget in $(gcloud billing budgets list --billing-account="$BILLING_ACCOUNT" \
                  --filter="displayName=domicilios-demo" --format="value(name)"); do
  gcloud billing budgets delete "$budget" --quiet
done
gcloud projects delete "$PROJECT_ID" --quiet
echo "Proyecto marcado para borrar. Revisa en unos días: https://console.cloud.google.com/billing"
