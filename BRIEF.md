# Rowguide v2 brief

Rowguide is an Android app that shows a run-length encoded bead pattern one row at a time and keeps the beader's place. This is a from-scratch rebuild of `/home/techyshishy/Code/rowguide` (Angular; read-only reference, do not copy its architecture) because that code is hard to change and lacks cross-device sync, bead needs against inventory, and a good way to get patterns in. The owner's separate app Bead Manager (`/home/techyshishy/Code/bead-manager`) imports patterns and tracks bead inventory; Rowguide shares its Firebase data and is primarily the follower. The main user is one person (also Bead Manager's one tester) beading at a landscape tablet; public release comes second.

The Specification section below is the requirement. **[keep]** behaves as the old app does, **[fix]** the old behavior is defective and this is the rule, **[new]** not in the old app.

## Acceptance cases

Build small synthetic fixtures for these; the owner's purchased patterns must not be committed.

1. Rows `A B C D` and `E F G H` combine to `E D F C G B H A`; toggling back restores both rows. The 54-bead case in `/home/techyshishy/Code/rowguide/packages/rowguide/projects/rowguide/src/app/shared/utils/row-transformation.spec.ts` also round-trips.
2. Rows differing by two or more beads: combine is not offered and rows show separately.
3. L/R: starting L gives `1&2 L, 3 R, 4 L, 5 R`; starting R gives `1&2 R, 3 L, 4 R`; constant L gives L on every row.
4. An unversioned `.rgp` with `id`, `image` and index-keyed `markedSteps`/`markedRows` imports with each mark on the same bead, its position restored and the image ignored. Importing it twice gives two projects.
5. A PDF, a truncated gzip and gzipped JSON with no rows are each refused with a message (the PDF's names Bead Manager); nothing is saved and the screen stays usable.
6. Export writes `<sanitized name>.rgp` to Downloads with `"version": 2`, no `id`, no `image`; re-importing it gives identical rows, colors, position and marks.
7. Stepping forward at a row's last step selects the next row's first; backward at a first step selects the previous row's last; past the final step shows "complete" with 100%; back at the very first step changes nothing; only one step is highlighted throughout.
8. Forward/back N stops at row ends; previous/next row lands on the first step. Bead count shows running and row totals, progress shows rows before the current one and percent of beads through the current step.
9. After a force-stop and relaunch, the same project, position, marks, per-project options and settings are there.
10. Mark mode: tapping toggles and recolors without moving; navigation buttons add no marks; clear all removes them.
11. The pattern picture for a fixed fixture matches Bead Manager's geometry pixel for pixel in block colors (hex values also drawn).
12. Signed out with networking off: import, follow, export and delete all work, and fonts and icons render.
13. Against the Firebase emulator with seeded `users_debug` data: a Bead Manager project appears marked as such, cannot be renamed, deleted or recolored, and its progress moves between two app instances. A local project is never written to Firestore.
14. An offline change that would move a newer position backwards produces the prompt; one that moves forward applies silently.
15. With seeded inventory, have/need/short per Delica code matches need = beads / 208; hex-only colors are listed unmatched; Rowguide writes nothing to inventory.
16. Delete account against the emulator leaves no document under the user and no auth user; local projects remain.
17. Screen stays awake on the following screen only; controls are reachable and labelled for a screen reader.
18. `./gradlew bundleRelease` produces a signed AAB with the owner's upload key, alongside store listing text and graphics, privacy policy and account-deletion pages.

Only the owner can check: real Google sign-in against the live project, feel on the real tablet, and the Play upload.

## Scope

**In:** the Specification below, Play test-track deliverables.
**Out:** PDF, typed-text and crochet import; web, desktop and iOS; migration of old app data; cover image upload; open-with/share import; clicker, volume-key and swipe input; writing inventory; languages other than English; analytics and crash reporting; code changes in other repositories.
**Later:** public production release; phone portrait polish; Miyuki permission for the catalog.

## Decisions made

- **Language / runtime:** Kotlin with Jetpack Compose, native Android; standard stack and the same as Bead Manager.
- **Key dependencies:** start from Bead Manager's `gradle/libs.versions.toml` (AGP 9.2.0, Kotlin 2.2.10, Gradle 9.4.1, Firebase BoM, Room, Hilt, kotlinx.serialization); JDK 21. Move a version only for a concrete reason.
- **Shape:** one app. Local projects in Room; shared data in Firestore with offline persistence; Google sign-in, optional.
- **Naming:** directory and repo `rowguide-v2`; app name "Rowguide"; application ID `com.techyshishy.rowguide2`; minSdk 28, targetSdk 36.
- **Catalog:** copy `/home/techyshishy/Code/bead-manager/delica-beads.json`, stripped to `code, hex, color_group, glass_group, finish, dyed, galvanized, plating` (no vendor names, prices, links or images). Some entries lack `finish`.
- **License:** MIT.

## Assumptions

- Light and dark follow the system; delete uses a confirmation dialog.
- "Rows done" counts rows before the current one; bead percent includes the current step.
- The Firebase emulator runs under a `demo-` project id with a placeholder config until the real `google-services.json` arrives.

## Environment (checked 2026-12-31)

- Present: JDK 21 and 25 under `/usr/lib/jvm`; Android SDK at `/home/techyshishy/Android/Sdk` (platforms 35 and 36, emulator 36.5.11, system images `android-35/google_apis_playstore_tablet` and `android-36.1/google_apis_playstore`); `/dev/kvm`; Node 22 via mise; Docker.
- Missing: Firebase CLI (`firebase-tools`, install through npm as a project tool); `ANDROID_HOME` is unset.
- Related: `/home/techyshishy/Code/bead-manager` (shared schema, `firestore.rules`, `data/rgp/`, `data/firestore/`, `domain/GenerateProjectPreviewUseCase.kt`); `/home/techyshishy/Code/rowguide` (old app; `/home/techyshishy/Code/rowguide/REQUIREMENTS.md` is the source of the Specification); `/home/techyshishy/Code/pxlpxl` (other `.rgp` producer).
- Credentials: Bead Manager's Firebase project. The owner supplies `google-services.json` for `com.techyshishy.rowguide2` and creates the upload key; neither is committed.

## Working with the owner during the build

When you need a change in Bead Manager or PXLPXL, a Firebase console step (registering the app, SHA-1 fingerprints including Play signing) or the upload key, give the owner a self-contained paste-ready prompt or exact steps, then wait; they forward it and it is completed while you are paused. Continue unrelated work first where you can. Never edit those repositories yourself.

# Specification

## 2. Domain model

- A project has a name, ordered rows, a color mapping, one current position, marks, and a source (Bead Manager or local). **[keep, source new]**
- A row is an ordered list of steps in working order. A step is a run: a positive bead count and a color key. **[keep]**
- Color keys are case-sensitive strings, normally letters (`A`, `AB`); PXLPXL files may use raw `#rrggbbaa`, including `#00000000` for an empty cell. **[keep]**
- The color mapping assigns each key a Delica code (`DB0001`: `DB` plus four digits) or a hex color. **[keep]**
- A project needs at least one row containing at least one step. **[keep]**
- Peyote widths alternate, so neighboring rows may differ in bead count. **[keep]**
- Position and marks identify the same beads regardless of display options such as combined rows. **[fix]**

## 3. Combined rows 1 and 2

Peyote strings its first two rows as one strand. Projects store them as two rows; combining is a per-project option.

- Combine: expand both rows to single beads, reverse Row 1, interleave starting with Row 2, re-compress. **[keep]**
- Combine only when the two bead counts differ by at most 1; otherwise show the rows separately and label them as separate. **[fix]**
- The combined row is labelled "Rows 1 & 2", followed by "Row 3". **[keep]**
- Offer the option whenever the two lengths differ by at most 1, and have it **on** by default for such projects. Nothing in the data says whether the rows were strung as one; the user turns it off when they were not.
- Toggling keeps the place at the same bead: take the first bead of the current step, find it in the other view, select the step holding it. Bead `k` (from 0) of the combined strand is bead `k/2` of Row 2 when `k` is even, and bead `(k-1)/2` of reversed Row 1 when odd.
- While combined, position row index 0 means the combined row and its step index counts combined steps; row index 1 is unused; later indexes are unchanged in both views.
- Marks on rows 1 and 2 are kept separately for each view and return when the view does. Combined-view marks are not exported to `.rgp`; an exported position is converted to separate-row terms.
- The combine flag of a Bead Manager project syncs with its progress.

Acceptance case: Row 1 = `A B C D` and Row 2 = `E F G H` combine to `E D F C G B H A`. The current repo also has a 54-bead case in `row-transformation.spec.ts`.

### L/R designators

A designator on each row header says which direction to hold the project for that row. Today's rule (L on odd rows, R on even) is wrong. **[fix]**

- Per project, when on: a starting side (L or R, default L) and a pattern, alternating (default) or constant.
- Alternating: rows 1 and 2, one pass, take the starting side, shown on the combined row or on both; row 3 takes the other side, and rows alternate from there.
- Constant: every row shows the starting side.
- Set by the user in Rowguide. It is not read from `.rgp` or from PDF labels, and is a local preference.

Acceptance cases, from real BeadTool charts: starting L gives `1&2 L, 3 R, 4 L, 5 R`; starting R gives `1&2 R, 3 L, 4 R`; constant L gives L on every row.

## 4. Import and export in Rowguide (`.rgp`)

### Format

- Gzipped JSON. Unversioned files: `id`, `name`, `rows[{id, steps[{id, count, description}]}]`; optional `position`, `markedSteps`, `markedRows`, `colorMapping`, `firstLastAppearanceMap`, `image`.
- `image`, when present (base64 PNG, a `data:` URL, or `{}`), is accepted and ignored. **[new]**
- PXLPXL writes rows numbered from 1, every second row right-to-left, with no position or image.
- The new version adds `"version": 2` and drops `id` and `image`. An `id` in an older file is ignored. **[new]**
- `position` is 0-based row and step indexes.
- Marks follow Bead Manager's convention: `markedSteps` is keyed by row id, then step id; `markedRows` by row id (keys are strings). Unversioned files from the current Rowguide key marks by 0-based index; convert them on import. **[new]**

### Behavior

- Import is a button that opens Android's file picker. No open-with or share-sheet entry.
- A successful import creates a local project and opens it, restoring any position and marks in the file; otherwise row 1, step 1. **[keep]**
- Every import creates a new project; it never overwrites one. Today a file whose internal id matches a local project replaces it, progress included. **[fix]**
- Files are validated before saving. Nothing is silently dropped or renumbered. **[fix]**
- Every failure ends with a clear message and a usable screen. **[fix]**
- A file that is not `.rgp` (a PDF, say) is refused with a pointer to Bead Manager. **[new]**
- Export includes rows, colors, position and marks, and no image. Saved to the device's Downloads. **[keep]**
- File name is the project name with `/ \ : * ? " < > |` replaced by `_`. **[fix]**

## 5. Following a pattern

- Rows are listed vertically with the current row open; each step is a chip showing `(count)key` plus a small swatch of the bead color. Chip fill shows state. **[keep, swatch new]**
- Landscape tablet layout: rows fill the width under a top line with project name and progress; the control bar runs along the bottom, in order: previous row, back N, previous step, bead count, next step, forward N, next row.
- Exactly one current step per project. Current, completed and marked states are visually distinct. **[keep]**
- Tap any step to move there. Tapping a row header opens or closes it without moving. **[keep]**
- Controls: previous/next step, back/forward N steps (stopping at the row ends), previous/next row (landing on the first step). N is 1 to 25, default 3. **[keep]**
- Stepping past either end of a row moves to the adjacent row (backwards lands on its last step). **[keep]**
- Past the last step, show "complete" and stay put. Before the first step, nothing changes. Today both can lose the highlight or jump. **[new, fix]**
- Only one step is ever highlighted. **[fix]**
- Every move saves at once. Reopening the app or project restores the position. **[keep]**
- Restoring a position never rewrites it or fights the user's scrolling. **[keep]**
- Scroll Offset, -4 to 1, default -1: which row sits at the top relative to the current row (-1 keeps one previous row visible). **[keep]**
- Zoom option: enlarges the current step and the two before it. **[keep]**
- First/last appearance option: flags the step where each color first and last appears, correct on the combined row too. **[keep, fix]**
- Bead count for the current row is always visible, as running total and row total. **[keep, new]**
- Progress: rows done / total and percent of beads done; completed rows dimmed. **[new]**
- The screen stays awake while following. **[new]**
- Nice to have, not required: fits a phone in portrait.
- With no project open, say how to get one. **[fix]**

### Marks

- Mark mode cycles off, then rose, amber, yellow, emerald, sky, violet. The active color is obvious on screen. **[keep]**
- In mark mode, tapping a step or row header toggles its mark: none to active color, same color to none, other color to recolor. It never moves the position. **[keep]**
- Row marks and step marks are independent and persist per project. **[keep]**
- Navigation buttons keep working in mark mode and never create marks. **[fix]**
- Clear all marks. **[new]**

## 6. Projects

- One list of local and Bead Manager projects, showing which is which, with name and row count; sort by name, date added, row count or color count. **[keep, new]**
- Open any project. The last open one reopens at launch. **[keep]**
- Local projects: rename, delete (with confirmation or undo). Names: not blank, at most 255 characters, no control characters; need not be unique. **[keep, fix]**
- Bead Manager projects: none of those; progress only.
- Details view: rows, widest row in beads, total beads, color count, saved position, pattern picture. **[keep]**
- Reset position to the start, with confirmation; marks stay. **[keep]**

### Pattern picture

Drawn from the run-length encoded rows, as Bead Manager's `GenerateProjectPreviewUseCase` does. Nothing is uploaded or taken from an imported file. **[new]**

- Flat peyote geometry: consecutive row pairs form one visual row; beads interleave column by column, odd columns dropped half a bead.
- Rows are taken by list position, not id. Every second row (the 2nd, 4th, ...) is stored right-to-left and reversed before drawing.
- Bead cells are 3 wide by 4 tall.
- Each key is drawn in its Delica color, or its hex value. A key with neither is left blank. (Bead Manager also leaves hex values blank.)
- Redraw when colors change.

## 7. Colors and bead needs

- Color table per project: key, first and last appearance (row and step), bead count, Delica code, swatch; sortable. **[keep]**
- Local projects: assign a code by picking from the catalog, not free text; clear all codes, with confirmation. **[fix]**
- Bead detail: code, swatch, color group, glass group, finishes, dyed, galvanized, plating; some entries have no finish. **[keep]**
- Signed in with Bead Manager inventory: have / need / short per code. Need sums counts across keys sharing a code, divided by beads per gram (Bead Manager uses an approximate 208), labelled an estimate. Hex-only colors are listed as unmatched. **[new]**

## 8. Sync and shared data

- Same Firebase project and Google sign-in as Bead Manager; Rowguide is registered as a second Android app.
- Bead Manager projects, with position and marks, follow the user across devices. **[new]**
- Works fully offline and reconciles later. **[new]**
- On reconciliation the newest change wins, except when it would move the position backwards (earlier row, or earlier step in the same row): then ask which position to keep. A change queued offline must never overwrite a newer one silently. **[new]**
- Projects live at `users/{uid}/projects/{id}`, grids in a `grid/` subcollection chunked at 200 rows, inventory at `users/{uid}/inventory/{code}` with `quantityGrams`. Debug builds use `users_debug`.
- Progress is kept under `users/{uid}/projects/{id}/progress/`, so position writes do not disturb the project document. Bead Manager's existing rules cover that path. It holds position, marks, combined-view marks, the combine flag and what conflict detection needs. With no progress record, seed from the `position`, `markedSteps` and `markedRows` fields on the project document.
- The schema is a contract between the two apps.
- Mark keys are row id and step id, Bead Manager's convention.
- Bead Manager can swap colors on a project in progress.

## 9. Settings and release

- Global settings: first/last markers, zoom current step, back/forward N, Scroll Offset. Per project: combine rows 1&2, L/R designators (on/off, starting side, alternating or constant). Toggles default off, except combine rows 1&2 (section 3).
- Privacy policy and Play data-safety form matching what the app does, including sync and inventory reads; account deletion.
- Delica catalog attribution and non-affiliation notice.
- MIT license.
- Delete account (required by Play): after a clear warning naming what goes, delete the whole shared account, including Bead Manager's inventory, projects (with `grid/` and `progress/`), orders, pins, favorites, preferences, stored images, and the sign-in itself (re-authenticate as needed). Debug builds act on `users_debug`. Rowguide-local projects stay on the device.
- Android auto backup is on, so local projects and progress survive a replaced tablet; the privacy policy says so.
- Privacy policy and account-deletion pages are written for GitHub Pages in the new repo.
- Fonts and icons bundled; no network needed to draw the interface. **[fix]**
- Accessibility: states not conveyed by color alone, screen-reader labels on steps and rows, named mark colors, scalable text. **[new]**
- Public test fixtures are the owner's own or licensed patterns, not purchased designs.

## Bead Manager tasks (done by the owner in Bead Manager, on your prompt)

- Own the Firebase security rules and indexes; deploy nothing Firebase from this repo.
- Read progress from `projects/{id}/progress/` where it uses position or marks (for example `.rgp` export), and delete that subcollection with its project.
- Confirm Bead Manager's stale whole-project writes cannot overwrite progress.
- Read and write the versioned `.rgp`: `id` is required by today's parser and must become optional, then go.
- Convert index-keyed marks in projects already imported from Rowguide files to id keys.
- Check row direction in synthesized stripe patterns: that code and the preview renderer appear to reverse opposite rows.
- Offer a choice of design in multi-design PDFs (the current Rowguide imports only the first).
- Check its PDF import against these rules, carried over from Rowguide:
  - BeadTool 4: strip headers, footers (`Created with BeadTool 4`), page numbers, `***...***` spans and the `Word Chart (Peyote)` title; re-join wrapped rows; take the contiguous block starting `Row 1&2 (L|R)` or `Row 1 (L|R)`; warn when the last row number differs from the rows imported; read the color key (`DB-3` is `DB0003`); handle 70 to 500+ rows and 150+ pages.
  - Splitting `Row 1&2`: expand to single beads indexed from 0; even indices in order are Row 2, odd indices reversed are Row 1. Acceptance case: `E D F C G B H A` gives Row 1 = `A B C D`, Row 2 = `E F G H`.
  - XLSM-style word chart: rows after a "word chart" heading as `n L|R beads` or `n & m L|R beads`, ending at the "grid" section; bare letters mean one bead. Real sample: `/home/techyshishy/Downloads/Spiral.pdf`.
- PXLPXL needs the versioned `.rgp` too.


## Build order

1. **Set up.** `git init`; commit `BRIEF.md` alone; in the second commit delete it and add the project layout, Gradle files and `.gitignore` (build output, `google-services.json`, keystores, local properties). Done when an empty app builds and the tree has no `BRIEF.md`.
2. **Acceptance tests, red.** Done when each headlessly checkable case fails because the behavior is missing.
3. **Riskiest part first:** progress sync and backwards-conflict detection against the Firebase emulator (Firestore's offline queue is last-write-wins by default), then combined-row position conversion. Done when cases 14 and 1 pass; if detection is infeasible, stop and report.
4. **Core,** thin slices, red then green.
5. **End to end** on a headless emulator, with screenshots as evidence.
6. **Docs:** `CLAUDE.md` with build, test, run, decisions and known limits; carry the Specification into `docs/`.
7. **Ship:** push to the owner's local Gitea.

## Handoff to the build agent

Run `/build-from-brief BRIEF.md`. For this project:

- `BRIEF.md` is committed alone first and removed in the second commit.
- Development is test-driven red/green.
- Self-acceptance uses an Android emulator on the host with `-no-window` (the owner approved this in place of a container) and the Firebase emulator. Create a dedicated tablet AVD; leave existing AVDs alone. Run `memguard` before starting emulators or big builds and gate on its exit status.
- Never point tests at the live Firebase project.
- Ship to the owner's local Gitea (`gitea-access` skill). No secrets in any commit.
- Anything needing sudo is requested with the exact command. Commit locally as you go; root-cause fixes only; stay in scope.

## Needs the owner

- A public contact address for the privacy policy and store listing (ask; do not assume one).
- `google-services.json`, SHA-1 registration and the upload key, during the build.

## Final report

Directory, how to install on the tablet and upload to the test track, per-case results with how each was checked, what is unverified, outstanding Bead Manager and PXLPXL work, and any assumption that changed.
