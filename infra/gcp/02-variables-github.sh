#!/usr/bin/env bash
# Step 2: tells the CI workflow where to deploy. They are variables, not secrets: none of them grants access
# by itself; only a workflow of this repository on main can trade its GitHub token for a Google one.
set -euo pipefail
source "$(dirname "$0")/config.sh"

PROJECT_NUMBER="$(gcloud projects describe "$PROJECT_ID" --format='value(projectNumber)')"
gh variable set GCP_PROJECT_ID --repo "$GITHUB_REPO" --body "$PROJECT_ID"
gh variable set GCP_REGION --repo "$GITHUB_REPO" --body "$REGION"
gh variable set GCP_WIF_PROVIDER --repo "$GITHUB_REPO" \
  --body "projects/$PROJECT_NUMBER/locations/global/workloadIdentityPools/github/providers/domicilios"
gh variable set GCP_DEPLOY_SA --repo "$GITHUB_REPO" --body "$DEPLOY_SA"
gh variable list --repo "$GITHUB_REPO"
