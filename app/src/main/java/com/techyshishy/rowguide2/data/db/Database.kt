package com.techyshishy.rowguide2.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** A project imported on this device. [content] holds its rows and colors as a `.rgp` file. */
@Entity(tableName = "projects")
class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val addedAt: Long,
    val rowCount: Int,
    val colorCount: Int,
    val content: ByteArray,
)

data class ProjectListing(
    val id: String,
    val name: String,
    val addedAt: Long,
    val rowCount: Int,
    val colorCount: Int,
)

@Entity(tableName = "progress")
data class ProgressEntity(
    @PrimaryKey val key: String,
    val state: String,
    val baseRevision: Long,
    val dirty: Boolean,
    val changedAt: Long,
)

@Entity(tableName = "preferences")
data class PreferenceEntity(@PrimaryKey val key: String, val value: String)

@Dao
interface RowguideDao {
    @Query("SELECT id, name, addedAt, rowCount, colorCount FROM projects")
    fun listings(): Flow<List<ProjectListing>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observeProject(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun project(id: String): ProjectEntity?

    @Upsert
    suspend fun putProject(project: ProjectEntity)

    @Query("UPDATE projects SET name = :name WHERE id = :id")
    suspend fun renameProject(id: String, name: String)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProject(id: String)

    @Query("SELECT * FROM progress WHERE `key` = :key")
    fun observeProgress(key: String): Flow<ProgressEntity?>

    @Query("SELECT * FROM progress WHERE `key` = :key")
    suspend fun progress(key: String): ProgressEntity?

    @Upsert
    suspend fun putProgress(progress: ProgressEntity)

    @Query("DELETE FROM progress WHERE `key` = :key")
    suspend fun deleteProgress(key: String)

    @Query("DELETE FROM progress WHERE `key` LIKE :prefix || '%'")
    suspend fun deleteProgressStartingWith(prefix: String)

    @Query("SELECT value FROM preferences WHERE `key` = :key")
    fun observePreference(key: String): Flow<String?>

    @Query("SELECT value FROM preferences WHERE `key` = :key")
    suspend fun preference(key: String): String?

    @Upsert
    suspend fun putPreference(preference: PreferenceEntity)

    @Query("DELETE FROM preferences WHERE `key` = :key")
    suspend fun deletePreference(key: String)
}

@Database(entities = [ProjectEntity::class, ProgressEntity::class, PreferenceEntity::class], version = 1)
abstract class RowguideDatabase : RoomDatabase() {
    abstract fun dao(): RowguideDao
}
