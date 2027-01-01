package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.model.ProgressState
import com.techyshishy.rowguide2.model.Row

/** This device's progress. [baseRevision] is the cloud revision the changes started from. */
data class LocalProgress(
    val state: ProgressState,
    val baseRevision: Long,
    val dirty: Boolean,
    val changedAt: Long,
)

data class RemoteProgress(
    val state: ProgressState,
    val revision: Long,
    val deviceId: String,
    val changedAt: Long,
)

sealed interface Reconciliation {
    data object InSync : Reconciliation
    data object Push : Reconciliation
    data object TakeRemote : Reconciliation
    data object Conflict : Reconciliation
}

/**
 * Decides what happens to this device's progress given the cloud's. The newest change wins,
 * except that the beader is asked whenever the outcome would move a position backwards.
 */
fun reconcile(rows: List<Row>, local: LocalProgress, remote: RemoteProgress?, deviceId: String): Reconciliation {
    val upToDate = if (local.dirty) Reconciliation.Push else Reconciliation.InSync
    if (remote == null || remote.revision == local.baseRevision) return upToDate
    if (!local.dirty) return Reconciliation.TakeRemote
    // Only this installation writes under its id, so the cloud holds an ancestor of the local state.
    if (remote.deviceId == deviceId) return Reconciliation.Push

    val ahead = compareProgress(rows, local.state, remote.state)
    val localIsNewer = local.changedAt >= remote.changedAt
    return when {
        ahead < 0 -> Reconciliation.Conflict
        ahead == 0 -> if (localIsNewer) Reconciliation.Push else Reconciliation.TakeRemote
        localIsNewer -> Reconciliation.Push
        else -> Reconciliation.Conflict
    }
}

/** Negative when [a] is earlier in the pattern than [b]. */
private fun compareProgress(rows: List<Row>, a: ProgressState, b: ProgressState): Int {
    // Once either device strings rows 1 and 2 as one, that is the order their beads go on.
    val strung = a.combine || b.combine
    fun rank(state: ProgressState): Triple<Int, Int, Int> {
        if (state.complete) return Triple(1, 0, 0)
        val view = PatternView(rows, state.combine)
        val (row, bead) = view.order(view.beadAt(state.position), strung)
        return Triple(0, row, bead)
    }
    return compareValuesBy(rank(a), rank(b), { it.first }, { it.second }, { it.third })
}
