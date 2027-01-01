#!/usr/bin/env bash
# Runs the instrumented tests on the dedicated emulator against the Firebase emulators.
# Needs the emulator booted and `npm run emulators` running.
set -euo pipefail
cd "$(dirname "$0")/.."
export ANDROID_SERIAL="${ANDROID_SERIAL:-emulator-5580}"
curl -sf http://127.0.0.1:8080/ >/dev/null || { echo "Firebase emulators are not running: npm run emulators" >&2; exit 1; }
exec ./gradlew connectedDebugAndroidTest -PfirebaseEmulator=true "$@"
