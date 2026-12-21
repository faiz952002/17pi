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

/*
 * Personal Development data (Dec 2026). A separate database so the protection database never needs
 * a migration for it. Everything stays on this phone; nothing is uploaded.
 */

/** What kind of time was logged. */
enum class ActivityKind { FOCUS, LEARNING, BREATHING }

@Entity(tableName = "activity", indices = [Index("day")])
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    /** Skill name for LEARNING, empty otherwise. Typed by the user. */
    val label: String,
    val day: Long,
    val startedAt: Long,
    val minutes: Int,
)

@Entity(tableName = "skill")
data class SkillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdDay: Long,
)

@Entity(tableName = "goal")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdDay: Long,
    /** Day the goal was removed (exclusive), or null while it is active. Kept so past weeks stay correct. */
    val removedDay: Long? = null,
)

@Entity(tableName = "goal_check", primaryKeys = ["goalId", "day"])
data class GoalCheckEntity(val goalId: Long, val day: Long)

/** Minutes website protection was running, per day (counted once a minute by the VPN service). */
@Entity(tableName = "protected_minutes")
data class ProtectedMinutesEntity(@PrimaryKey val day: Long, val minutes: Int)

data class KindMinutes(val kind: String, val total: Int)
data class LabelMinutes(val label: String, val total: Int)
data class DayMinutes(val day: Long, val total: Int)

@Dao
interface GrowthDao {
    @Insert suspend fun insertActivity(a: ActivityEntity)

    @Query("SELECT kind, SUM(minutes) AS total FROM activity WHERE day BETWEEN :from AND :to GROUP BY kind")
    fun minutesByKind(from: Long, to: Long): Flow<List<KindMinutes>>

    @Query("SELECT label, SUM(minutes) AS total FROM activity WHERE kind = 'LEARNING' AND day BETWEEN :from AND :to GROUP BY label")
    fun learningByLabel(from: Long, to: Long): Flow<List<LabelMinutes>>

    @Query("SELECT day, SUM(minutes) AS total FROM activity WHERE kind = :kind AND day BETWEEN :from AND :to GROUP BY day")
    fun minutesByDay(kind: String, from: Long, to: Long): Flow<List<DayMinutes>>

    @Query("SELECT * FROM skill ORDER BY name") fun skills(): Flow<List<SkillEntity>>
    @Insert suspend fun insertSkill(s: SkillEntity)
    @Query("DELETE FROM skill WHERE id = :id") suspend fun deleteSkill(id: Long)

    @Query("SELECT * FROM goal") fun goals(): Flow<List<GoalEntity>>
    @Insert suspend fun insertGoal(g: GoalEntity)
    @Query("UPDATE goal SET removedDay = :day WHERE id = :id") suspend fun removeGoal(id: Long, day: Long)

    @Query("SELECT * FROM goal_check WHERE day BETWEEN :from AND :to") fun checks(from: Long, to: Long): Flow<List<GoalCheckEntity>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun check(c: GoalCheckEntity)
    @Query("DELETE FROM goal_check WHERE goalId = :goalId AND day = :day") suspend fun uncheck(goalId: Long, day: Long)

    @Query("INSERT OR IGNORE INTO protected_minutes(day, minutes) VALUES(:day, 0)") suspend fun ensureDay(day: Long)
    @Query("UPDATE protected_minutes SET minutes = minutes + 1 WHERE day = :day") suspend fun addMinute(day: Long)
    @Query("SELECT COALESCE(SUM(minutes), 0) FROM protected_minutes WHERE day BETWEEN :from AND :to") fun protectedMinutes(from: Long, to: Long): Flow<Long>

    @Query("DELETE FROM activity") suspend fun clearActivities()
    @Query("DELETE FROM skill") suspend fun clearSkills()
    @Query("DELETE FROM goal") suspend fun clearGoals()
    @Query("DELETE FROM goal_check") suspend fun clearChecks()
    @Query("DELETE FROM protected_minutes") suspend fun clearProtected()
}

@Database(
    entities = [ActivityEntity::class, SkillEntity::class, GoalEntity::class, GoalCheckEntity::class, ProtectedMinutesEntity::class],
    version = 1, exportSchema = true,
)
abstract class GrowthDatabase : RoomDatabase() {
    abstract fun growth(): GrowthDao

    companion object {
        fun create(context: Context): GrowthDatabase =
            Room.databaseBuilder(context, GrowthDatabase::class.java, "seventeenpi-growth.db").build()
    }
}
