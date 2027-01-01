package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.core.Reconciliation.Conflict
import com.techyshishy.rowguide2.core.Reconciliation.InSync
import com.techyshishy.rowguide2.core.Reconciliation.Push
import com.techyshishy.rowguide2.core.Reconciliation.TakeRemote
import com.techyshishy.rowguide2.fixtures.Fixtures
import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.ProgressState
import org.junit.Assert.assertEquals
import org.junit.Test

class ReconcileTest {
    private val rows = Fixtures.sampleRows

    private fun state(row: Int, step: Int, combine: Boolean = false, complete: Boolean = false) =
        ProgressState(Position(row, step), complete = complete, combine = combine)

    private fun local(state: ProgressState, base: Long = 1, dirty: Boolean = true, at: Long = 300) =
        LocalProgress(state, base, dirty, at)

    private fun remote(state: ProgressState, revision: Long = 2, device: String = "other", at: Long = 200) =
        RemoteProgress(state, revision, device, at)

    private fun decide(local: LocalProgress, remote: RemoteProgress?) = reconcile(rows, local, remote, "me")

    @Test
    fun nothingInTheCloudYet() {
        assertEquals(Push, decide(local(state(1, 0), base = 0), null))
        assertEquals(InSync, decide(local(state(1, 0), base = 0, dirty = false), null))
    }

    @Test
    fun unchangedCloudTakesAnyLocalChangeEvenBackwards() {
        assertEquals(Push, decide(local(state(0, 0), base = 2), remote(state(3, 0))))
        assertEquals(InSync, decide(local(state(0, 0), base = 2, dirty = false), remote(state(3, 0))))
    }

    @Test
    fun cleanDeviceFollowsTheCloud() {
        assertEquals(TakeRemote, decide(local(state(3, 0), dirty = false), remote(state(0, 1))))
    }

    @Test
    fun ownUnacknowledgedWriteIsNotAConflict() {
        assertEquals(Push, decide(local(state(0, 0)), remote(state(3, 0), device = "me")))
    }

    @Test
    fun earlierStepInTheSameRowIsBackwards() {
        assertEquals(Conflict, decide(local(state(2, 0)), remote(state(2, 1))))
    }

    @Test
    fun olderChangeThatIsAheadStillAsks() {
        assertEquals(Conflict, decide(local(state(3, 0), at = 100), remote(state(2, 0), at = 200)))
    }

    @Test
    fun samePositionTakesTheNewerChange() {
        assertEquals(Push, decide(local(state(2, 0), at = 300), remote(state(2, 0), at = 200)))
        assertEquals(TakeRemote, decide(local(state(2, 0), at = 100), remote(state(2, 0), at = 200)))
    }

    @Test
    fun completeIsPastTheLastStep() {
        assertEquals(Conflict, decide(local(state(3, 1)), remote(state(3, 1, complete = true))))
        assertEquals(Push, decide(local(state(3, 1, complete = true)), remote(state(3, 1))))
    }

    @Test
    fun combinedAndSeparatePositionsCompareByStrandOrder() {
        // Strand E D F C G B H A: combined step 4 is G; row 2 step 0 is E, row 1 step 0 is A (last).
        assertEquals(Conflict, decide(local(state(1, 0, combine = false)), remote(state(0, 4, combine = true))))
        assertEquals(Push, decide(local(state(0, 0, combine = false)), remote(state(0, 4, combine = true))))
    }
}
