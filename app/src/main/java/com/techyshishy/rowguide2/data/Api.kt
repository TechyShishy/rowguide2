package com.techyshishy.rowguide2.data

import com.techyshishy.rowguide2.core.Side
import com.techyshishy.rowguide2.core.SidePattern
import com.techyshishy.rowguide2.model.Pattern
import com.techyshishy.rowguide2.model.ProgressState
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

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

    /** The project once its rows are available; null once it no longer exists. */
    fun observe(id: String): Flow<Project?>
    suspend fun import(bytes: ByteArray): String
    suspend fun export(id: String): ExportedFile

    /** Rename, delete and color changes are refused for Bead Manager projects. */
    suspend fun rename(id: String, name: String)
    suspend fun delete(id: String)

    /** A null [color] clears the key. */
    suspend fun setColor(id: String, key: String, color: String?)
    suspend fun clearColors(id: String)
    fun progress(id: String): Flow<ProgressState>
    suspend fun saveProgress(id: String, state: ProgressState)
    fun conflict(id: String): Flow<ProgressConflict?>
    suspend fun resolveConflict(id: String, keepThisDevice: Boolean)
}

/** Settings that apply to every project. */
@Serializable
data class Settings(
    val firstLastMarkers: Boolean = false,
    val zoomCurrent: Boolean = false,
    val jumpSize: Int = 3,
    val scrollOffset: Int = -1,
) {
    companion object {
        val JUMP_SIZES = 1..25
        val SCROLL_OFFSETS = -4..1
    }
}

/** Per-project preferences that stay on this device. */
@Serializable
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

    /**
     * Deletes everything the account holds, Bead Manager's data included, then the sign-in.
     * Local projects stay on the device.
     */
    suspend fun deleteAccount(freshGoogleIdToken: String)
}
