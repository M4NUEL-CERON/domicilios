#!/usr/bin/env bash
# Pause between demos. Cloud Run already scales to zero by itself; the database is the only thing that bills
# by the hour, so it is stopped (its 10 GB disk is still billed, cents per month). encender.sh starts it again.
set -euo pipefail
source "$(dirname "$0")/config.sh"
gcloud sql instances patch "$DB_INSTANCE" --activation-policy=NEVER --project="$PROJECT_ID"
