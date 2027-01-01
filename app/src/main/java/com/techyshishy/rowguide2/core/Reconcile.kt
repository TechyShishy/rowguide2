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

fun reconcile(rows: List<Row>, local: LocalProgress, remote: RemoteProgress?, deviceId: String): Reconciliation = TODO()
