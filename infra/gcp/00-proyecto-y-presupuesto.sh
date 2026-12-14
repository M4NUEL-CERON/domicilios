#!/usr/bin/env bash
# Step 0, before anything that costs money: the project, its billing link and a budget alert.
set -euo pipefail
source "$(dirname "$0")/config.sh"

gcloud projects create "$PROJECT_ID" --name="Domicilios demo"
gcloud billing projects link "$PROJECT_ID" --billing-account="$BILLING_ACCOUNT"
gcloud config set project "$PROJECT_ID"
gcloud services enable billingbudgets.googleapis.com

# Emails the billing account's admins at 50 %, 90 % and 100 % of the amount, counting only this project.
# A budget is an alarm, not a limit: Google keeps billing past 100 %. The teardown is borrar-todo.sh.
gcloud billing budgets create \
  --billing-account="$BILLING_ACCOUNT" \
  --display-name="domicilios-demo" \
  --budget-amount="${PRESUPUESTO_USD}USD" \
  --filter-projects="projects/$PROJECT_ID" \
  --threshold-rule=percent=0.5 \
  --threshold-rule=percent=0.9 \
  --threshold-rule=percent=1.0

gcloud billing budgets list --billing-account="$BILLING_ACCOUNT" --format="table(displayName,amount.specifiedAmount.units)"
