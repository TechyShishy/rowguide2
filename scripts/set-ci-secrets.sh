#!/usr/bin/env bash
# Copies the local signing key and Firebase config into the GitHub repository's Actions secrets.
# Run again whenever either changes. Values are passed on stdin and never printed.
set -euo pipefail
cd "$(dirname "$0")/.."

property() { sed -n "s/^$1=//p" keystore.properties | tr -d '\n'; }

gh secret set GOOGLE_SERVICES_JSON <app/google-services.json
base64 -w0 "$(property storeFile)" | gh secret set ANDROID_KEYSTORE_BASE64
property storePassword | gh secret set ANDROID_KEYSTORE_PASSWORD
property keyAlias | gh secret set ANDROID_KEY_ALIAS
property keyPassword | gh secret set ANDROID_KEY_PASSWORD
