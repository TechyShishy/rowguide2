package com.techyshishy.rowguide2.data.cloud

import android.util.Log
import com.techyshishy.rowguide2.core.LocalProgress
import com.techyshishy.rowguide2.core.Reconciliation
import com.techyshishy.rowguide2.core.RemoteProgress
import com.techyshishy.rowguide2.core.reconcile
import com.techyshishy.rowguide2.data.ProgressStore
import com.techyshishy.rowguide2.model.Row
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * Moves progress between the local store and the cloud. Progress is only ever written inside a
 * server transaction, so nothing waits in Firestore's offline queue where it could later
 * overwrite a newer position unseen.
 */
class ProgressSync(
    private val cloud: Cloud,
    private val store: ProgressStore,
    private val deviceId: String,
) {
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val mutableConflicts = MutableStateFlow<Map<String, RemoteProgress>>(emptyMap())

    /** The cloud's side of each unresolved conflict, by local progress key. */
    val conflicts: StateFlow<Map<String, RemoteProgress>> = mutableConflicts

    private fun lock(key: String) = locks.getOrPut(key) { Mutex() }

    /** Applies a snapshot of the cloud record. [fromServer] is false for cached data. */
    suspend fun receive(
        uid: String,
        projectId: String,
        rows: List<Row>,
        remote: RemoteProgress?,
        fromServer: Boolean,
    ) {
        val key = progressKey(uid, projectId)
        var pending = false
        store.locked {
            val local = store.read(key)
            when {
                local?.dirty == true -> pending = true
                // A cache can lag behind what this device already knows.
                remote != null && (local == null || remote.revision > local.baseRevision ||
                    (fromServer && remote.revision != local.baseRevision)) ->
                    store.write(key, LocalProgress(remote.state, remote.revision, false, remote.changedAt))
            }
        }
        if (pending && fromServer) push(uid, projectId, rows)
    }

    /** Sends a pending local change, or raises a conflict. Leaves it pending when offline. */
    suspend fun push(uid: String, projectId: String, rows: List<Row>) {
        val key = progressKey(uid, projectId)
        lock(key).withLock {
            var again = true
            while (again) again = attempt(uid, projectId, rows, key)
        }
    }

    /** Returns true when the local record changed while it was being sent. */
    private suspend fun attempt(uid: String, projectId: String, rows: List<Row>, key: String): Boolean {
        val local = store.read(key)
        if (local == null || !local.dirty) {
            clearConflict(key)
            return false
        }
        val outcome = try {
            cloud.db.runTransaction { transaction ->
                // Never recreate progress under a project Bead Manager has deleted.
                if (!transaction.get(cloud.project(uid, projectId)).exists()) return@runTransaction Outcome.Gone
                val document = cloud.progress(uid, projectId)
                val remote = toRemoteProgress(transaction.get(document))
                when (reconcile(rows, local, remote, deviceId)) {
                    Reconciliation.Push -> {
                        val revision = (remote?.revision ?: 0) + 1
                        transaction.set(document, RemoteProgress(local.state, revision, deviceId, local.changedAt).toDocument())
                        Outcome.Sent(revision)
                    }
                    Reconciliation.TakeRemote -> Outcome.Take(checkNotNull(remote))
                    Reconciliation.Conflict -> Outcome.Conflict(checkNotNull(remote))
                    Reconciliation.InSync -> Outcome.Gone
                }
            }.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.i("RowguideSync", "progress not sent yet: ${e.message}")
            return false
        }
        var again = false
        store.locked {
            val current = store.read(key) ?: return@locked
            val unchanged = current.changedAt == local.changedAt
            when (outcome) {
                is Outcome.Sent -> {
                    store.write(key, current.copy(baseRevision = outcome.revision, dirty = !unchanged))
                    again = !unchanged
                    clearConflict(key)
                }
                is Outcome.Take -> {
                    if (unchanged) {
                        val remote = outcome.remote
                        store.write(key, LocalProgress(remote.state, remote.revision, false, remote.changedAt))
                        clearConflict(key)
                    } else {
                        again = true
                    }
                }
                is Outcome.Conflict -> mutableConflicts.update { it + (key to outcome.remote) }
                Outcome.Gone -> clearConflict(key)
            }
        }
        return again
    }

    suspend fun resolve(uid: String, projectId: String, rows: List<Row>, keepThisDevice: Boolean, now: Long) {
        val key = progressKey(uid, projectId)
        val remote = conflicts.value[key] ?: return
        store.locked {
            val local = store.read(key) ?: return@locked
            store.write(
                key,
                if (keepThisDevice) {
                    local.copy(baseRevision = remote.revision, changedAt = now, dirty = true)
                } else {
                    LocalProgress(remote.state, remote.revision, false, remote.changedAt)
                },
            )
        }
        clearConflict(key)
        if (keepThisDevice) push(uid, projectId, rows)
    }

    fun clearConflict(key: String) = mutableConflicts.update { it - key }

    private sealed interface Outcome {
        data class Sent(val revision: Long) : Outcome
        data class Take(val remote: RemoteProgress) : Outcome
        data class Conflict(val remote: RemoteProgress) : Outcome
        data object Gone : Outcome
    }

    companion object {
        fun progressKey(uid: String, projectId: String) = "cloud:$uid/$projectId"
    }
}
