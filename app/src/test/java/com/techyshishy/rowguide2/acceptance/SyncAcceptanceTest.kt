package com.techyshishy.rowguide2.acceptance

import com.techyshishy.rowguide2.core.LocalProgress
import com.techyshishy.rowguide2.core.Reconciliation
import com.techyshishy.rowguide2.core.RemoteProgress
import com.techyshishy.rowguide2.core.reconcile
import com.techyshishy.rowguide2.fixtures.Fixtures
import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.ProgressState
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncAcceptanceTest {
    private val rows = Fixtures.sampleRows
    private fun state(row: Int, step: Int) = ProgressState(Position(row, step), combine = false)
    private fun remote(row: Int, step: Int, changedAt: Long) = RemoteProgress(state(row, step), 2, "other", changedAt)
    private fun offline(row: Int, step: Int, changedAt: Long) = LocalProgress(state(row, step), 1, true, changedAt)

    @Test
    fun case14_offlineChangeThatWouldMoveBackwardsPrompts() {
        assertEquals(Reconciliation.Conflict, reconcile(rows, offline(1, 0, 300), remote(2, 0, 200), "me"))
        assertEquals(Reconciliation.Conflict, reconcile(rows, offline(1, 0, 100), remote(2, 0, 200), "me"))
    }

    @Test
    fun case14_offlineChangeThatMovesForwardAppliesSilently() {
        assertEquals(Reconciliation.Push, reconcile(rows, offline(3, 0, 300), remote(2, 0, 200), "me"))
    }
}
