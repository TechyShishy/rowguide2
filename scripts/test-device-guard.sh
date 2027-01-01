#!/usr/bin/env bash
# Test builds and test runs must only reach an emulator: a physical device may be attached over
# wireless adb, where they would replace the installed app or wipe its data. Checks the guards
# with dry runs, so nothing is installed.
cd "$(dirname "$0")/.."
failed=0

expect() { # expect refuse|allow SERIAL command...
    local want=$1 serial=$2 got=allow
    shift 2
    ANDROID_SERIAL=$serial "$@" >/dev/null 2>&1 || got=refuse
    [[ $got == "$want" ]] || { echo "FAIL: ANDROID_SERIAL='$serial' $*: expected $want, got $got"; failed=1; }
}

gradle() { ./gradlew --dry-run -q "$@"; }
export -f gradle

expect refuse "" bash -c 'gradle installDebug -PfirebaseEmulator=true'
expect refuse "adb-1234._adb-tls-connect._tcp" bash -c 'gradle installDebug -PfirebaseEmulator=true'
expect allow emulator-5580 bash -c 'gradle installDebug -PfirebaseEmulator=true'
expect refuse "" bash -c 'gradle connectedDebugAndroidTest'
expect allow emulator-5580 bash -c 'gradle connectedDebugAndroidTest -PfirebaseEmulator=true'
expect allow "" bash -c 'gradle installDebug'
expect allow "" bash -c 'gradle assembleDebug -PfirebaseEmulator=true'
# The end-to-end scripts clear app data, so they refuse before touching anything.
expect refuse "adb-1234._adb-tls-connect._tcp" env PYTHONDONTWRITEBYTECODE=1 python3 -c 'import sys; sys.path.insert(0, "e2e"); import run'
expect allow emulator-5580 env PYTHONDONTWRITEBYTECODE=1 python3 -c 'import sys; sys.path.insert(0, "e2e"); import run'

[[ $failed == 0 ]] && echo "OK: test builds and runs are limited to emulators"
exit $failed
