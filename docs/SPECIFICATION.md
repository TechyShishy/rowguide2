# Rowguide specification

The requirement the app was built to. **[keep]** behaves as the earlier Angular app did, **[fix]** replaces a defect in it, **[new]** is new here. Section numbers start at 2.

## 2. Domain model

- A project has a name, ordered rows, a color mapping, one current position, marks, and a source (Bead Manager or local). **[keep, source new]**
- A row is an ordered list of steps in working order. A step is a run: a positive bead count and a color key. **[keep]**
- Color keys are case-sensitive strings, normally letters (`A`, `AB`); PXLPXL files may use raw `#rrggbbaa`, including `#00000000` for an empty cell. **[keep]**
- The color mapping assigns each key a Delica code (`DB0001`: `DB` plus four digits, some with a finish letter such as `DB1844F`) or a hex color. **[keep]**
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

Example: Row 1 = `A B C D` and Row 2 = `E F G H` combine to `E D F C G B H A`. The tests also hold a 54-bead case.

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
- Forward from a row's first step counts that step as one of the N: with N = 3 the steps visited are 1, 3, 6, 9, and back retraces them. It always moves at least one step. **[new]**
- Previous row after next row returns to the step next row left from, through as many presses as there were next rows. Anything else that moves the position forgets this, as does a move from another device or switching rows 1 and 2 between combined and separate; marking does not. It is kept only while the project stays open. **[new]**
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

- A button on the following screen is filled with the mark color, names it, and holds the switch for mark mode. It looks muted while mark mode is off. **[new]**
- Tapping the button in mark mode moves to the next color: rose, amber, yellow, emerald, sky, violet, then rose again. While off, tapping the button does nothing; switching on uses the color shown. **[fix]**
- The color is remembered across projects while the app runs, and starts at rose after a restart. **[keep]**
- Going back to the project list or opening another project turns mark mode off. A visit to the project's details or colors screen and back keeps it on. **[new]**
- In mark mode, tapping a step or row header toggles its mark: none to active color, same color to none, other color to recolor. It never moves the position. **[keep]**
- Row marks and step marks are independent and persist per project. **[keep]**
- Navigation buttons keep working in mark mode and never create marks. **[fix]**
- Clear all marks. **[new]**

## 6. Projects

- One list of local and Bead Manager projects, showing which is which, with name and row count; sort by name, date added, row count or color count. **[keep, new]**
- Open any project. The last open one reopens at launch. **[keep]**
- Local projects: rename, delete (with confirmation or undo). Names: not blank, at most 255 characters, no control characters; need not be unique. **[keep, fix]**
- Bead Manager projects: none of those; progress only.
- Details view: rows, widest row in beads, total beads, color count, saved position, pattern pictures. **[keep]**
- Reset position to the start, with confirmation; marks stay. **[keep]**

### Pattern picture

Drawn from the run-length encoded rows, as Bead Manager's `GenerateProjectPreviewUseCase` does. Nothing is uploaded or taken from an imported file. **[new]**

- Flat peyote geometry: consecutive row pairs form one visual row; beads interleave column by column, odd columns dropped half a bead.
- Rows are taken by list position, not id. Every second row (the 2nd, 4th, ...) is stored right-to-left and reversed before drawing.
- Bead cells are 3 wide by 4 tall.
- Each key is drawn in its Delica color, or its hex value. A key with neither is left blank. (Bead Manager also leaves hex values blank.)
- Redraw when colors change.
- The Details page shows two pictures, labelled "Finished" and "Progress", side by side; on a screen too narrow for both they stack. **[new]**
- The progress picture follows the saved position, in combined and separate views. Beads before the current step keep their colors; later beads are washed out (low saturation, pulled toward light gray so white and black beads change too); the current step's beads keep their colors inside a white-and-black outline. Marks are not drawn. Once the pattern is complete it matches the finished picture. **[new]**
- Tapping either picture on the Details page opens it over the whole screen, fitted. A labelled Close button and Back leave; a tap does not. **[new]**
- There, pinch zooms between fit and a limit where single beads are large, with sharp bead edges; drag moves a zoomed picture without letting it leave the screen; double-tap returns to fit.

## 7. Colors and bead needs

- Color table per project: key, first and last appearance (row and step), beads used of the color's total, Delica code, swatch; sortable, the used column by total. **[keep]**
- Beads used: those through the saved position, the current step included, in whichever view shows; the total once the pattern is complete. Marks do not count. **[new]**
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
