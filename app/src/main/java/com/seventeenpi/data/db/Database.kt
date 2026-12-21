package com.seventeenpi.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** Where a protection action happened. */
enum class EventSource { WEBSITE, MEDIA, SCREEN }

/**
 * Minimal protection statistics: only time, source and level.
 * No URL, domain, file name or image is stored.
 */
@Entity(tableName = "protection_event", indices = [Index("timestamp")])
data class ProtectionEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val source: String,
    /** "BLOCK" or "BLUR". */
    val level: String,
)

/**
 * A user-selected media item that has been classified. The URI is encrypted with a
 * Keystore key; [uriHash] is a one-way hash used to look items up.
 */
@Entity(tableName = "media_item", indices = [Index(value = ["uriHash"], unique = true)])
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uriHash: String,
    val encryptedUri: String,
    val isVideo: Boolean,
    /** "ALLOW", "BLUR" or "BLOCK". Never downgraded once stored. */
    val level: String,
    val analyzedAt: Long,
    val framesAnalysed: Int,
)

data class LevelCount(val level: String, val total: Int)
data class SourceCount(val source: String, val level: String, val total: Int)

@Dao
interface ProtectionEventDao {
    @Insert
    suspend fun insert(e: ProtectionEventEntity)

    @Query("SELECT level, COUNT(*) AS total FROM protection_event GROUP BY level")
    fun countsByLevel(): Flow<List<LevelCount>>

    @Query("SELECT source, level, COUNT(*) AS total FROM protection_event GROUP BY source, level")
    fun countsBySource(): Flow<List<SourceCount>>

    @Query("SELECT COUNT(*) FROM protection_event WHERE timestamp >= :since")
    fun countSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM protection_event WHERE level = :level AND timestamp >= :from AND timestamp < :to")
    fun countLevelBetween(level: String, from: Long, to: Long): Flow<Int>

    @Query("DELETE FROM protection_event WHERE timestamp < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)

    @Query("DELETE FROM protection_event")
    suspend fun clear()
}

@Dao
interface MediaItemDao {
    @Query("SELECT * FROM media_item ORDER BY analyzedAt DESC")
    fun all(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_item WHERE uriHash = :hash LIMIT 1")
    suspend fun byHash(hash: String): MediaItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MediaItemEntity)

    @Query("SELECT MAX(analyzedAt) FROM media_item")
    fun lastAnalyzedAt(): Flow<Long?>

    @Query("DELETE FROM media_item WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM media_item")
    suspend fun clear()
}

@Database(entities = [ProtectionEventEntity::class, MediaItemEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun events(): ProtectionEventDao
    abstract fun media(): MediaItemDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "seventeenpi.db").build()
    }
}
