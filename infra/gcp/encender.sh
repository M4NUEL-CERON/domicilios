#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "$0")/config.sh"
gcloud sql instances patch "$DB_INSTANCE" --activation-policy=ALWAYS --project="$PROJECT_ID"
