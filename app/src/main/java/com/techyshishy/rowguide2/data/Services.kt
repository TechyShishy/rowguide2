package com.techyshishy.rowguide2.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.techyshishy.rowguide2.core.Side
import com.techyshishy.rowguide2.core.SidePattern
import com.techyshishy.rowguide2.model.Pattern
import com.techyshishy.rowguide2.model.ProgressState
import kotlinx.coroutines.flow.Flow

enum class ProjectSource { LOCAL, BEAD_MANAGER }

data class ProjectSummary(
    val id: String,
    val name: String,
    val source: ProjectSource,
    val rowCount: Int,
    val colorCount: Int,
    val addedAt: Long,
)

data class Project(val id: String, val name: String, val source: ProjectSource, val pattern: Pattern)

class ExportedFile(val name: String, val bytes: ByteArray)

/** Two devices moved apart; the beader picks which position to keep. */
data class ProgressConflict(val thisDevice: ProgressState, val otherDevice: ProgressState)

interface ProjectRepository {
    fun projects(): Flow<List<ProjectSummary>>
    suspend fun project(id: String): Project?
    suspend fun import(bytes: ByteArray): String
    suspend fun export(id: String): ExportedFile
    suspend fun rename(id: String, name: String)
    suspend fun delete(id: String)
    suspend fun setColor(id: String, key: String, color: String?)
    fun progress(id: String): Flow<ProgressState>
    suspend fun saveProgress(id: String, state: ProgressState)
    fun conflict(id: String): Flow<ProgressConflict?>
    suspend fun resolveConflict(id: String, keepThisDevice: Boolean)
}

/** Settings that apply to every project. */
data class Settings(
    val firstLastMarkers: Boolean = false,
    val zoomCurrent: Boolean = false,
    val jumpSize: Int = 3,
    val scrollOffset: Int = -1,
)

/** Per-project preferences that stay on this device. */
data class ProjectOptions(
    val designators: Boolean = false,
    val startSide: Side = Side.L,
    val sidePattern: SidePattern = SidePattern.ALTERNATING,
)

interface SettingsRepository {
    val settings: Flow<Settings>
    suspend fun update(change: (Settings) -> Settings)
    fun options(projectId: String): Flow<ProjectOptions>
    suspend fun saveOptions(projectId: String, options: ProjectOptions)
    fun lastOpenProject(): Flow<String?>
    suspend fun setLastOpenProject(projectId: String?)
}

interface CloudAccount {
    val userId: Flow<String?>
    suspend fun signInWithGoogleIdToken(idToken: String)
    suspend fun signOut()
    suspend fun deleteAccount(freshGoogleIdToken: String)
}

/** Everything one installed app holds: its local database and its connection to Firebase. */
class RowguideServices(
    context: Context,
    firebaseApp: FirebaseApp,
    databaseName: String,
) {
    val projects: ProjectRepository get() = TODO()
    val account: CloudAccount get() = TODO()
    val settings: SettingsRepository get() = TODO()

    /** Grams on hand by Delica code; empty when signed out. */
    val inventory: Flow<Map<String, Double>> get() = TODO()

    /** Removes every local project and setting. */
    suspend fun clearLocalData(): Unit = TODO()

    fun close(): Unit = TODO()
}
