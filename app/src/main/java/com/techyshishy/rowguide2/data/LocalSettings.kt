package com.techyshishy.rowguide2.data

import com.techyshishy.rowguide2.data.db.PreferenceEntity
import com.techyshishy.rowguide2.data.db.RowguideDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

private const val SETTINGS = "settings"
private const val LAST_OPEN = "lastOpen"
private val json = Json { ignoreUnknownKeys = true }

class LocalSettings(private val dao: RowguideDao) : SettingsRepository {
    private val mutex = Mutex()

    private fun decode(value: String?): Settings =
        value?.let { json.decodeFromString<Settings>(it) } ?: Settings()

    override val settings: Flow<Settings> = dao.observePreference(SETTINGS).map(::decode).distinctUntilChanged()

    override suspend fun update(change: (Settings) -> Settings) = mutex.withLock {
        val next = change(decode(dao.preference(SETTINGS)))
        val bounded = next.copy(
            jumpSize = next.jumpSize.coerceIn(Settings.JUMP_SIZES),
            scrollOffset = next.scrollOffset.coerceIn(Settings.SCROLL_OFFSETS),
        )
        dao.putPreference(PreferenceEntity(SETTINGS, json.encodeToString(Settings.serializer(), bounded)))
    }

    override fun options(projectId: String): Flow<ProjectOptions> =
        dao.observePreference("options:$projectId")
            .map { value -> value?.let { json.decodeFromString<ProjectOptions>(it) } ?: ProjectOptions() }
            .distinctUntilChanged()

    override suspend fun saveOptions(projectId: String, options: ProjectOptions) = dao.putPreference(
        PreferenceEntity("options:$projectId", json.encodeToString(ProjectOptions.serializer(), options)),
    )

    override fun lastOpenProject(): Flow<String?> = dao.observePreference(LAST_OPEN).distinctUntilChanged()

    override suspend fun setLastOpenProject(projectId: String?) {
        if (projectId == null) {
            dao.deletePreference(LAST_OPEN)
        } else {
            dao.putPreference(PreferenceEntity(LAST_OPEN, projectId))
        }
    }
}
