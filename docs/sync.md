# Data shared with Bead Manager

The schema is a contract between the two apps. Debug builds use `users_debug` in place of `users`.

| Path | Rowguide |
|---|---|
| `users/{uid}/projects/{id}` | reads `name`, `createdAt`, `rowCount`, `colorMapping`, and `position`, `markedSteps`, `markedRows` as a starting point |
| `.../projects/{id}/grid/{n}` | reads `rows`, 200 per chunk |
| `.../projects/{id}/progress/current` | reads and writes |
| `users/{uid}/inventory/{code}` | reads `quantityGrams`; never writes |

Only account deletion removes anything.

## Progress record

| Field | Meaning |
|---|---|
| `position` | `{row, step}`, 0-based, in the terms of the view named by `combine` |
| `complete` | moved past the last step |
| `combine` | rows 1 and 2 are shown as one strand |
| `markedSteps`, `markedRows` | marks 1..6 keyed by row id, then step id (strings) |
| `combinedMarkedSteps`, `combinedMarkedRows` | marks on the combined strand; step ids count its runs from 1 |
| `revision` | increases by one with every write |
| `deviceId` | the writing installation |
| `changedAt` | when the beader made the change, epoch milliseconds, device clock |

While `combine` is true and rows 1 and 2 differ by at most one bead, position row 0 is the combined
strand, row 1 is unused and later rows keep their indexes. A reader that needs separate-row terms
(an `.rgp` export, say) converts: bead `k` of the strand is bead `k/2` of row 2 when `k` is even,
and bead `(k-1)/2` of reversed row 1 when odd.

With no record, progress starts from the project document's fields, which are in separate-row terms.

## Writing

Progress is written only in a server transaction that compares `revision` with the one the change
started from (`core/Reconcile.kt`). A writer that sets the document directly defeats conflict
detection, and Firestore's offline queue would apply it last-write-wins.
