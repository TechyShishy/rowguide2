#!/usr/bin/env bash
# Lets tag builds of the GitHub repository upload to Play without a stored key. Safe to re-run.
# Needs `gcloud auth login` with owner rights on the Cloud project, and `gh`.
# Usage: scripts/setup-play-publishing.sh CLOUD_PROJECT_ID
#
# Afterwards, invite the printed service account in Play Console (Users and permissions) and give it
# this app's "Release apps to testing tracks" permission.
set -euo pipefail
cd "$(dirname "$0")/.."

project=${1:?usage: $0 CLOUD_PROJECT_ID}
account=rowguide-play
email=$account@$project.iam.gserviceaccount.com
pool=github
provider=rowguide2
repo_id=$(gh api 'repos/{owner}/{repo}' --jq .id)
number=$(gcloud projects describe "$project" --format='value(projectNumber)')

gcloud services enable --project "$project" \
    androidpublisher.googleapis.com iamcredentials.googleapis.com sts.googleapis.com

gcloud iam service-accounts describe "$email" --project "$project" >/dev/null 2>&1 ||
    gcloud iam service-accounts create "$account" --project "$project" --display-name "Rowguide Play upload"

gcloud iam workload-identity-pools describe $pool --project "$project" --location global >/dev/null 2>&1 ||
    gcloud iam workload-identity-pools create $pool --project "$project" --location global --display-name "GitHub Actions"

gcloud iam workload-identity-pools providers describe $provider --project "$project" --location global \
    --workload-identity-pool $pool >/dev/null 2>&1 ||
    gcloud iam workload-identity-pools providers create-oidc $provider --project "$project" --location global \
        --workload-identity-pool $pool \
        --issuer-uri https://token.actions.githubusercontent.com \
        --attribute-mapping 'google.subject=assertion.sub,attribute.repository_id=assertion.repository_id' \
        --attribute-condition "assertion.repository_id == '$repo_id' && assertion.ref.startsWith('refs/tags/v')"

gcloud iam service-accounts add-iam-policy-binding "$email" --project "$project" \
    --role roles/iam.workloadIdentityUser \
    --member "principalSet://iam.googleapis.com/projects/$number/locations/global/workloadIdentityPools/$pool/attribute.repository_id/$repo_id" \
    >/dev/null

gh variable set GCP_WORKLOAD_IDENTITY_PROVIDER \
    --body "projects/$number/locations/global/workloadIdentityPools/$pool/providers/$provider"
gh variable set PLAY_SERVICE_ACCOUNT --body "$email"

echo "Invite this account in Play Console: $email"
