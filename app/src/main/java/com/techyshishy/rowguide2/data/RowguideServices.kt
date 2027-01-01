package com.techyshishy.rowguide2.data

import android.content.Context
import androidx.room.Room
import com.google.firebase.FirebaseApp
import com.techyshishy.rowguide2.core.LocalProgress
import com.techyshishy.rowguide2.core.Rgp
import com.techyshishy.rowguide2.core.RgpFile
import com.techyshishy.rowguide2.core.importedState
import com.techyshishy.rowguide2.core.isValidName
import com.techyshishy.rowguide2.core.separatePosition
import com.techyshishy.rowguide2.data.cloud.Cloud
import com.techyshishy.rowguide2.data.cloud.CloudProject
import com.techyshishy.rowguide2.data.cloud.ProgressSync
import com.techyshishy.rowguide2.data.cloud.toCloudProject
import com.techyshishy.rowguide2.data.cloud.toRemoteProgress
import com.techyshishy.rowguide2.data.cloud.toRows
import com.techyshishy.rowguide2.data.db.ProjectEntity
import com.techyshishy.rowguide2.data.db.RowguideDatabase
import com.techyshishy.rowguide2.model.Pattern
import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.ProgressState
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val LOCAL = "local:"
private const val SHARED = "cloud:"
private const val RETRY_MILLIS = 15_000L
private const val DELETE_TIMEOUT_MILLIS = 120_000L

private const val READ_ONLY = "Change Bead Manager projects in Bead Manager."

/** The signed-in user's Bead Manager projects; [projects] is null until first read. */
private data class CloudState(val uid: String?, val projects: List<CloudProject>?)

/** Everything one installed app holds: its local database and its connection to Firebase. */
@OptIn(ExperimentalCoroutinesApi::class)
class RowguideServices(
    context: Context,
    firebaseApp: FirebaseApp,
    databaseName: String,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val database = Room.databaseBuilder(context, RowguideDatabase::class.java, databaseName).build()
    private val dao = database.dao()
    private val cloud = Cloud(firebaseApp)
    private val store = ProgressStore(dao)
    private val sync = ProgressSync(cloud, store, deviceId(context, databaseName))
    private val deletingAccount = MutableStateFlow(false)

    val settings: SettingsRepository = LocalSettings(dao)

    private val userId: Flow<String?> =
        combine(cloud.userIds(), deletingAccount) { uid, deleting -> uid.takeUnless { deleting } }
            .distinctUntilChanged()

    private val cloudState: StateFlow<CloudState> = userId.flatMapLatest { uid ->
        if (uid == null) {
            flowOf(CloudState(null, emptyList()))
        } else {
            cloudProjects(uid).map { CloudState(uid, it) }.onStart { emit(CloudState(uid, null)) }
        }
    }.stateIn(scope, SharingStarted.Eagerly, CloudState(cloud.currentUserId, null))

    /** Grams on hand by Delica code; empty when signed out. */
    val inventory: Flow<Map<String, Double>> = userId.flatMapLatest { uid ->
        if (uid == null) {
            flowOf(emptyMap())
        } else {
            cloud.inventory(uid).map { snapshot ->
                snapshot.documents.mapNotNull { document ->
                    (document.get("quantityGrams") as? Number)?.let { document.id to it.toDouble() }
                }.toMap()
            }.onStart { emit(emptyMap()) }
        }
    }

    init {
        scope.launch { keepProgressInStep() }
    }

    private fun cloudProjects(uid: String): Flow<List<CloudProject>> =
        cloud.projectList(uid).flatMapLatest { snapshot ->
            val projects = snapshot.documents.mapNotNull(::toCloudProject)
            if (projects.isEmpty()) {
                flowOf(emptyList())
            } else {
                // Reading every grid up front is what lets any project open offline.
                combine(
                    projects.map { project ->
                        cloud.grid(uid, project.id).transform { grid ->
                            val chunks = grid.documents.sortedBy { it.id.toIntOrNull() ?: 0 }.map(::toRows)
                            val rows = if (chunks.any { it == null }) null else chunks.flatMap { it!! }
                            emit(project.copy(rows = rows?.takeIf { it.size == project.rowCount }))
                        }.onStart { emit(project) }
                    },
                ) { it.toList() }
            }
        }

    /** Watches every Bead Manager project's progress record and retries unsent changes. */
    private suspend fun keepProgressInStep() {
        cloudState
            .map { state -> state.uid to state.projects.orEmpty().mapNotNull { p -> p.rows?.let { p.id to it } } }
            .distinctUntilChanged()
            .collectLatest { (uid, projects) ->
                if (uid == null) return@collectLatest
                coroutineScope {
                    for ((id, rows) in projects) {
                        launch {
                            cloud.progressChanges(uid, id).collect { snapshot ->
                                sync.receive(uid, id, rows, toRemoteProgress(snapshot), !snapshot.metadata.isFromCache)
                            }
                        }
                        launch {
                            while (true) {
                                sync.push(uid, id, rows)
                                delay(RETRY_MILLIS)
                            }
                        }
                    }
                }
            }
    }

    private fun cloudProject(id: String): Flow<CloudProject?> = cloudState
        .filter { it.projects != null }
        .map { state -> state.projects!!.firstOrNull { SHARED + it.id == id } }
        .distinctUntilChanged()

    val projects: ProjectRepository = object : ProjectRepository {
        override fun projects(): Flow<List<ProjectSummary>> = combine(dao.listings(), cloudState) { local, shared ->
            local.map {
                ProjectSummary(it.id, it.name, ProjectSource.LOCAL, it.rowCount, it.colorCount, it.addedAt)
            } + shared.projects.orEmpty().map {
                ProjectSummary(SHARED + it.id, it.name, ProjectSource.BEAD_MANAGER, it.rowCount, it.colors.size, it.addedAt)
            }
        }

        override fun observe(id: String): Flow<Project?> = if (id.startsWith(LOCAL)) {
            dao.observeProject(id).map { it?.toProject() }
        } else {
            cloudProject(id).transform { project ->
                when {
                    project == null -> emit(null)
                    project.rows != null ->
                        emit(Project(id, project.name, ProjectSource.BEAD_MANAGER, Pattern(project.rows, project.colors)))
                }
            }.distinctUntilChanged()
        }

        override suspend fun import(bytes: ByteArray): String = withContext(Dispatchers.Default) {
            val file = Rgp.decode(bytes)
            val id = LOCAL + UUID.randomUUID()
            val now = System.currentTimeMillis()
            val state = importedState(file.pattern.rows, file.position ?: Position(0, 0), file.marks)
            store.write(id, LocalProgress(state, 0, false, now))
            dao.putProject(entity(id, file.name, now, file.pattern))
            id
        }

        override suspend fun export(id: String): ExportedFile {
            val project = checkNotNull(observe(id).first()) { "This project no longer exists." }
            val state = progress(id).first()
            val rows = project.pattern.rows
            val file = RgpFile(project.name, project.pattern, separatePosition(rows, state), state.marks)
            return ExportedFile(Rgp.fileName(project.name), Rgp.encode(file))
        }

        private fun requireLocal(id: String) {
            if (!id.startsWith(LOCAL)) throw UnsupportedOperationException(READ_ONLY)
        }

        override suspend fun rename(id: String, name: String) {
            requireLocal(id)
            require(isValidName(name)) { "A name needs 1 to 255 characters and no control characters." }
            dao.renameProject(id, name)
        }

        override suspend fun delete(id: String) {
            requireLocal(id)
            dao.deleteProject(id)
            dao.deleteProgress(id)
            dao.deletePreference("options:$id")
            if (settings.lastOpenProject().first() == id) settings.setLastOpenProject(null)
        }

        override suspend fun setColor(id: String, key: String, color: String?) =
            recolor(id) { if (color == null) it - key else it + (key to color) }

        override suspend fun clearColors(id: String) = recolor(id) { emptyMap() }

        private suspend fun recolor(id: String, change: (Map<String, String>) -> Map<String, String>) {
            requireLocal(id)
            val current = dao.project(id) ?: return
            val project = current.toProject()
            val pattern = project.pattern.copy(colors = change(project.pattern.colors))
            dao.putProject(entity(id, current.name, current.addedAt, pattern))
        }

        override fun progress(id: String): Flow<ProgressState> = if (id.startsWith(LOCAL)) {
            store.observe(id).map { it?.state ?: ProgressState() }.distinctUntilChanged()
        } else {
            val docId = id.removePrefix(SHARED)
            cloudState.map { it.uid }.filterNotNull().distinctUntilChanged().flatMapLatest { uid ->
                combine(store.observe(ProgressSync.progressKey(uid, docId)), cloudProject(id)) { local, project ->
                    local?.state ?: project?.rows?.let { importedState(it, project.seedPosition, project.seedMarks) }
                }
            }.filterNotNull().distinctUntilChanged()
        }

        override suspend fun saveProgress(id: String, state: ProgressState) {
            val shared = !id.startsWith(LOCAL)
            val uid = if (shared) checkNotNull(cloud.currentUserId) { "Signed out." } else null
            val key = if (uid != null) ProgressSync.progressKey(uid, id.removePrefix(SHARED)) else id
            store.locked {
                val previous = store.read(key)
                val now = maxOf(System.currentTimeMillis(), (previous?.changedAt ?: 0) + 1)
                store.write(key, LocalProgress(state, previous?.baseRevision ?: 0, shared, now))
            }
            if (uid != null) {
                scope.launch {
                    val project = cloudProject(id).first()
                    project?.rows?.let { sync.push(uid, project.id, it) }
                }
            }
        }

        override fun conflict(id: String): Flow<ProgressConflict?> {
            val uid = cloud.currentUserId
            if (id.startsWith(LOCAL) || uid == null) return flowOf(null)
            val key = ProgressSync.progressKey(uid, id.removePrefix(SHARED))
            return combine(sync.conflicts, store.observe(key)) { conflicts, local ->
                val remote = conflicts[key]
                if (remote == null || local == null) null else ProgressConflict(local.state, remote.state)
            }.distinctUntilChanged()
        }

        override suspend fun resolveConflict(id: String, keepThisDevice: Boolean) {
            val uid = cloud.currentUserId ?: return
            val project = cloudProject(id).first() ?: return
            val rows = project.rows ?: return
            sync.resolve(uid, project.id, rows, keepThisDevice, System.currentTimeMillis())
        }
    }

    val account: CloudAccount = object : CloudAccount {
        override val userId: Flow<String?> = cloud.userIds().distinctUntilChanged()

        override suspend fun signInWithGoogleIdToken(idToken: String) = cloud.signIn(idToken)

        override suspend fun signOut() = cloud.signOut()

        override suspend fun deleteAccount(freshGoogleIdToken: String) {
            cloud.reauthenticate(freshGoogleIdToken)
            val uid = checkNotNull(cloud.currentUserId)
            // Stops syncing first, so nothing is written back while it is being removed.
            deletingAccount.value = true
            try {
                withTimeout(DELETE_TIMEOUT_MILLIS) { cloud.deleteAccount(uid) }
                dao.deleteProgressStartingWith(ProgressSync.progressKey(uid, ""))
            } finally {
                deletingAccount.value = false
            }
        }
    }

    private fun entity(id: String, name: String, addedAt: Long, pattern: Pattern) = ProjectEntity(
        id,
        name,
        addedAt,
        pattern.rows.size,
        pattern.rows.flatMap { it.steps }.distinctBy { it.key }.size,
        Rgp.encode(RgpFile("stored", pattern)),
    )

    private fun ProjectEntity.toProject() = Project(id, name, ProjectSource.LOCAL, Rgp.decode(content).pattern)

    /** Removes every local project and setting. */
    suspend fun clearLocalData() = withContext(Dispatchers.IO) { database.clearAllTables() }

    fun close() {
        // Sync reads the database, so it has to have stopped before the database goes away.
        runBlocking { checkNotNull(scope.coroutineContext[Job]).cancelAndJoin() }
        database.close()
    }

    /** Identifies this installation to other devices; a restored backup gets a new one. */
    private fun deviceId(context: Context, databaseName: String): String {
        val file = File(context.noBackupFilesDir, "device-$databaseName")
        if (!file.exists()) file.writeText(UUID.randomUUID().toString())
        return file.readText()
    }
}

private fun <T> Flow<T>.filter(predicate: (T) -> Boolean): Flow<T> = transform { if (predicate(it)) emit(it) }
