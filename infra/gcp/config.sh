# Shared settings for every script in this folder. Edit before the first run.
PROJECT_ID="domicilios-demo-CAMBIAR"     # globally unique, 6-30 chars, lowercase
REGION="us-central1"                     # also hard-coded in panel-restaurante/firebase.json
BILLING_ACCOUNT=""                       # gcloud billing accounts list
PRESUPUESTO_USD=5                        # alerts at 50 %, 90 % and 100 % of this; it does NOT stop spending
GITHUB_REPO="M4NUEL-CERON/domicilios"

DB_INSTANCE="domicilios-db"
RUN_SA="pedidos-run@${PROJECT_ID}.iam.gserviceaccount.com"
DEPLOY_SA="github-deployer@${PROJECT_ID}.iam.gserviceaccount.com"

if [[ "$PROJECT_ID" == *CAMBIAR* || -z "$BILLING_ACCOUNT" ]]; then
  echo "Edita infra/gcp/config.sh: PROJECT_ID y BILLING_ACCOUNT" >&2
  exit 1
fi
