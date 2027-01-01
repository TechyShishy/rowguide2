package com.techyshishy.rowguide2.data

import com.techyshishy.rowguide2.core.LocalProgress
import com.techyshishy.rowguide2.data.db.ProgressEntity
import com.techyshishy.rowguide2.data.db.RowguideDao
import com.techyshishy.rowguide2.model.ProgressState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/** Local progress records; the screen always shows what is stored here. */
class ProgressStore(private val dao: RowguideDao) {
    private val mutex = Mutex()

    /** Makes a read-then-write of a record atomic. */
    suspend fun <T> locked(block: suspend () -> T): T = mutex.withLock { block() }

    private fun ProgressEntity.toProgress() =
        LocalProgress(Json.decodeFromString<ProgressState>(state), baseRevision, dirty, changedAt)

    suspend fun read(key: String): LocalProgress? = dao.progress(key)?.toProgress()

    fun observe(key: String): Flow<LocalProgress?> = dao.observeProgress(key).map { it?.toProgress() }

    suspend fun write(key: String, progress: LocalProgress) = dao.putProgress(
        ProgressEntity(
            key,
            Json.encodeToString(ProgressState.serializer(), progress.state),
            progress.baseRevision,
            progress.dirty,
            progress.changedAt,
        ),
    )
}
