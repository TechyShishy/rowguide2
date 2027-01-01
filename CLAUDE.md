# Rowguide

Native Android (Kotlin, Compose) bead pattern follower for a beader at a landscape tablet. Shares
a Firebase project with the owner's Bead Manager app (`~/Code/bead-manager`), which imports
patterns and tracks inventory. Behavior is specified in `docs/SPECIFICATION.md`; the shared data
in `docs/sync.md`.

## Build

JDK 21, Android SDK (`sdk.dir` in `local.properties`), platform 36.

- `./gradlew assembleDebug` — `-PfirebaseEmulator=true` points it at the local emulators
- `npm install`, once, for the Firebase tools
- `scripts/check-release.sh` — signed AAB plus the store material checks

Without `app/google-services.json` the app builds and works signed out. The upload key comes from
`keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) or the matching
`ANDROID_KEYSTORE_*` variables. Neither file is committed.

The version name comes from the latest `v*` tag (`git describe`). The version code is the git commit count, so commit before building a bundle to upload: two builds of
the same commit share a code. Rewriting history can lower it below one Play has already seen.

GitHub Actions: `ci.yml` tests and builds a debug APK on `main` and pull requests; `release.yml`
builds the signed AAB on a `v*` tag and uploads it as the `release-aab` artifact. Both read
repository secrets, set from the local files with `scripts/set-ci-secrets.sh`.

A `v*` tag also releases the bundle to Play internal testing. It signs in to Google without a stored
key (`scripts/setup-play-publishing.sh`), and only tag builds of this repository may do so. Each tag
needs its own commit, since Play refuses a version code twice.

## Test

Development is test-driven: a failing test is committed before the code that passes it. Run
`memguard` before the emulator or a large build and stop if it fails.

1. `./gradlew testDebugUnitTest` — pure logic
2. `npm run emulators` (leave running)
3. Boot the dedicated tablet AVD; leave other AVDs alone:
   `~/Android/Sdk/emulator/emulator -avd rowguide_tablet -port 5580 -no-window -no-audio -no-snapshot -gpu swiftshader_indirect`
4. `scripts/instrumented.sh` — instrumented tests
5. `ANDROID_SERIAL=emulator-5580 ./gradlew installDebug -PfirebaseEmulator=true && e2e/run.py <screenshot dir>` — the installed
   app end to end: system file picker, force-stop, airplane mode, conflict prompt, account deletion;
   then `e2e/screens.py <screenshot dir>` for the following-screen cases

The AVD is `pixel_tablet` on `system-images;android-35;google_apis_playstore_tablet;x86_64`.
Gradle refuses connected tests, and installs of emulator builds, unless `ANDROID_SERIAL` names an
emulator, and the e2e scripts do the same: a physical device may be attached over wireless adb.
`scripts/test-device-guard.sh` checks this. Any other `adb` command needs `-s emulator-5580`.

Tests never touch the live Firebase project. Gradle may report "Process crashed" for a failing
instrumented run; the real result is in logcat under `TestRunner`.

Acceptance coverage: pure cases in `app/src/test/.../acceptance/`, screen and cloud cases in
`app/src/androidTest/`, case 18 in `scripts/check-release.sh`. Fixtures are synthetic; never
commit purchased patterns.

## Issues

Tracked in GitHub Issues, using the templates in `.github/ISSUE_TEMPLATE/`. The repository is public:
write "user", not a name, and show only made-up patterns, never purchased ones.

- One issue per distinct change; feedback with two asks becomes two issues.
- Labels: exactly one of `bug`, `enhancement`, `chore`; one or more `area:*`; exactly one of `p1`
  (blocks beading), `p2` (gets in the way), `p3` (nice to have). `needs-info` and `blocked` only while
  true; `user-feedback` and `accessibility` as they apply.
- Milestone: the user-facing release it ships in.
- Each issue gets a red test commit, then a fix commit ending in `Refs #N`. Do not use `Fixes #N`.
- A shipped issue stays open until the owner closes it or says to, once the user has tried the build.

## Layout

- `core/` — pattern, view, following, file format, sync decision; no Android types
- `data/` — Room store, Firestore access, the sync engine; `RowguideServices` wires one installation
- `ui/` — Compose screens

## Decisions

- **Progress never enters Firestore's offline write queue.** It is saved in Room first and sent
  only in a server transaction (`data/cloud/ProgressSync.kt`), because queued writes are
  last-write-wins and would overwrite a newer position unseen.
- **Conflicts:** the beader is asked when this device's unsent position is behind the cloud's, or
  ahead of it but older. A device with nothing unsent follows the cloud silently, backwards too.
- **Row 1, step 1 in a file means not started**, so it opens at the start of whichever view shows.
- **`RowguideServices` is built by constructor** so tests can run two installations in one process;
  Hilt only provides the app's instance.
- **Debug builds are `com.techyshishy.rowguide2.debug`**, so they install beside the release app.
  `google-services.json` needs a client for both ids, or the build fails.
- **`firebase/rules/`** is a copy of Bead Manager's rules for the emulators. Deploy nothing
  Firebase from here.
- **Release resource shrinking** must keep the sign-in strings looked up by name (`res/raw/keep.xml`).

## Known limits

- The earlier Angular app, with its combine setting on (off by default), saved position and marks
  in combined-row indexes. Its files do not say so. They are read as separate-row indexes, so such
  a file can restore one row off, or be refused as out of range.
- A sync conflict is shown when its project is open.
- Conflict age relies on device clocks.
- Bead Manager deleting a project leaves its `grid/` documents behind. Clients cannot list
  orphaned subcollections, so account deletion cannot reach them.
- Real Google sign-in, the live Firebase project, a physical tablet, Android backup restore,
  API 28 and phone portrait layout are untested.
- `google-services.json` for a debug build writes to `users_debug`; the release build to `users`.
