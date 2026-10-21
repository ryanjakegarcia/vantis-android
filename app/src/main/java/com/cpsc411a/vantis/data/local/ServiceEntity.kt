package com.cpsc411a.vantis.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Last-seen snapshot of one service, flattened for Room. Lets the list render
 * instantly on launch and stay readable when the tunnel is down.
 */
@Entity(tableName = "services")
data class ServiceEntity(
    @PrimaryKey val name: String,
    val description: String,
    val unit: String,
    val scope: String,
    val boot: String,
    val status: String,
    val statusText: String,
    val active: String,
    val enabled: String,
    val restarts: Int,
    val since: String?,
    val running: Boolean,
    val healthStatus: String,
    val healthSummary: String,
    val healthDetail: String,
    val bootDrift: String,
    val error: String,
    val vramMb: Int,
    /** comma-separated; Room has no List<String> column without converters */
    val actions: String,
    val allowed: String,
    val fetchedAt: Long
) {
    val actionList: List<String> get() = actions.split(',').filter { it.isNotBlank() }
    val allowedList: List<String> get() = allowed.split(',').filter { it.isNotBlank() }
}

@Dao
interface ServiceDao {
    @Query("SELECT * FROM services ORDER BY name")
    fun observeAll(): Flow<List<ServiceEntity>>

    @Query("SELECT * FROM services WHERE name = :name")
    fun observe(name: String): Flow<ServiceEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ServiceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ServiceEntity)

    @Query("DELETE FROM services WHERE name NOT IN (:keep)")
    suspend fun deleteAllExcept(keep: List<String>)

    @Query("DELETE FROM services")
    suspend fun clear()

    @Query("SELECT MAX(fetchedAt) FROM services")
    fun observeLastFetch(): Flow<Long?>
}

@Database(entities = [ServiceEntity::class], version = 1, exportSchema = false)
abstract class VantisDatabase : RoomDatabase() {
    abstract fun serviceDao(): ServiceDao
}
