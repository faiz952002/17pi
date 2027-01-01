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
enum class ActivityKind { FOCUS, LEARNING, BREATHING, MEDITATION, WORKOUT, READING }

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

// ───── v2 (Dec 2026): habits, tasks, journal, wellness, life goals, money, challenges ─────

@Entity(tableName = "habit")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    /** True for a habit to reduce: a check then means "stayed away from it today". */
    val reduce: Boolean,
    /** Weekdays bit mask (engine Days). */
    val mask: Int,
    /** Reminder time in minutes after midnight, or null. */
    val reminderMin: Int?,
    val createdDay: Long,
    val archivedDay: Long?,
)

@Entity(tableName = "habit_check", primaryKeys = ["habitId", "day"])
data class HabitCheckEntity(val habitId: Long, val day: Long)

@Entity(tableName = "task")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** 0 normal, 1 high, 2 top. */
    val priority: Int,
    val startDay: Long,
    val dueDay: Long?,
    val dueMin: Int?,
    /** engine Recurrence name. */
    val recurrence: String,
    val doneOneOff: Boolean,
    val createdAt: Long,
    val deleted: Boolean,
)

/** One row per day a task was completed (history, and done-state of recurring tasks). */
@Entity(tableName = "task_done", primaryKeys = ["taskId", "day"])
data class TaskDoneEntity(val taskId: Long, val day: Long, val at: Long)

@Entity(tableName = "journal", indices = [Index(value = ["day"], unique = true)])
data class JournalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long,
    val learned: String,
    val achieved: String,
    val improve: String,
    val grateful: String,
    val tomorrow: String,
    /** 1 (very low) … 5 (very good), or null. */
    val mood: Int?,
    val notes: String,
    val updatedAt: Long,
)

/** Water glasses and sleep the person entered for a day (17π does not measure them). */
@Entity(tableName = "wellness")
data class WellnessEntity(@PrimaryKey val day: Long, val water: Int, val sleepMinutes: Int?, val steps: Int? = null)

@Entity(tableName = "life_goal")
data class LifeGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val area: String,
    /** WEEK, MONTH, YEAR or LONG. */
    val horizon: String,
    val why: String,
    val deadlineDay: Long?,
    val createdDay: Long,
    val doneDay: Long?,
)

@Entity(tableName = "milestone", indices = [Index("goalId")])
data class MilestoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val title: String,
    val doneDay: Long?,
)

@Entity(tableName = "expense", indices = [Index("day")])
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long,
    val paise: Long,
    val category: String,
    val note: String,
)

/** Monthly limit per spending category. */
@Entity(tableName = "budget")
data class BudgetEntity(@PrimaryKey val category: String, val limitPaise: Long)

@Entity(tableName = "saving_goal")
data class SavingGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetPaise: Long,
    val savedPaise: Long,
    val createdDay: Long,
)

@Entity(tableName = "challenge_join")
data class ChallengeJoinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val challengeKey: String,
    val startDay: Long,
    val endedDay: Long?,
)

@Entity(tableName = "challenge_check", primaryKeys = ["joinId", "day"])
data class ChallengeCheckEntity(val joinId: Long, val day: Long)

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

    // ───── v2 ─────
    @Query("SELECT kind, label, day, minutes FROM activity WHERE day BETWEEN :from AND :to ORDER BY startedAt DESC")
    fun activitiesBetween(from: Long, to: Long): Flow<List<ActivityRow>>
    @Query("SELECT COALESCE(SUM(minutes), 0) FROM activity WHERE kind = 'FOCUS'") fun focusMinutesTotal(): Flow<Long>
    @Query("SELECT * FROM activity ORDER BY startedAt DESC LIMIT :limit") fun recentActivities(limit: Int): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM habit WHERE archivedDay IS NULL ORDER BY id") fun habits(): Flow<List<HabitEntity>>
    @Query("SELECT * FROM habit") suspend fun allHabits(): List<HabitEntity>
    @Insert suspend fun insertHabit(h: HabitEntity): Long
    @androidx.room.Update suspend fun updateHabit(h: HabitEntity)
    @Query("UPDATE habit SET archivedDay = :day WHERE id = :id") suspend fun archiveHabit(id: Long, day: Long)
    @Query("SELECT * FROM habit_check WHERE day BETWEEN :from AND :to") fun habitChecks(from: Long, to: Long): Flow<List<HabitCheckEntity>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun checkHabit(c: HabitCheckEntity)
    @Query("DELETE FROM habit_check WHERE habitId = :id AND day = :day") suspend fun uncheckHabit(id: Long, day: Long)

    @Query("SELECT * FROM task WHERE deleted = 0 ORDER BY priority DESC, dueDay IS NULL, dueDay, dueMin IS NULL, dueMin, id") fun tasks(): Flow<List<TaskEntity>>
    @Query("SELECT * FROM task WHERE deleted = 0") suspend fun allTasks(): List<TaskEntity>
    @Insert suspend fun insertTask(t: TaskEntity): Long
    @androidx.room.Update suspend fun updateTask(t: TaskEntity)
    @Query("SELECT * FROM task_done WHERE day BETWEEN :from AND :to") fun taskDone(from: Long, to: Long): Flow<List<TaskDoneEntity>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertTaskDone(d: TaskDoneEntity)
    @Query("DELETE FROM task_done WHERE taskId = :id AND day = :day") suspend fun deleteTaskDone(id: Long, day: Long)

    @Query("SELECT * FROM journal ORDER BY day DESC") fun journal(): Flow<List<JournalEntity>>
    @Query("SELECT * FROM journal WHERE day = :day") suspend fun journalFor(day: Long): JournalEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveJournal(j: JournalEntity)
    @Query("DELETE FROM journal WHERE id = :id") suspend fun deleteJournal(id: Long)

    @Query("SELECT * FROM wellness WHERE day BETWEEN :from AND :to") fun wellness(from: Long, to: Long): Flow<List<WellnessEntity>>
    @Query("SELECT * FROM wellness WHERE day = :day") suspend fun wellnessFor(day: Long): WellnessEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveWellness(w: WellnessEntity)

    @Query("SELECT * FROM life_goal ORDER BY doneDay IS NOT NULL, deadlineDay IS NULL, deadlineDay, id") fun lifeGoals(): Flow<List<LifeGoalEntity>>
    @Insert suspend fun insertLifeGoal(g: LifeGoalEntity): Long
    @androidx.room.Update suspend fun updateLifeGoal(g: LifeGoalEntity)
    @Query("DELETE FROM life_goal WHERE id = :id") suspend fun deleteLifeGoal(id: Long)
    @Query("SELECT * FROM milestone ORDER BY id") fun milestones(): Flow<List<MilestoneEntity>>
    @Insert suspend fun insertMilestone(m: MilestoneEntity): Long
    @Query("UPDATE milestone SET doneDay = :day WHERE id = :id") suspend fun setMilestoneDone(id: Long, day: Long?)
    @Query("DELETE FROM milestone WHERE id = :id") suspend fun deleteMilestone(id: Long)
    @Query("DELETE FROM milestone WHERE goalId = :goalId") suspend fun deleteMilestonesOf(goalId: Long)

    @Query("SELECT * FROM expense WHERE day BETWEEN :from AND :to ORDER BY day DESC, id DESC") fun expenses(from: Long, to: Long): Flow<List<ExpenseEntity>>
    @Insert suspend fun insertExpense(e: ExpenseEntity): Long
    @Query("DELETE FROM expense WHERE id = :id") suspend fun deleteExpense(id: Long)
    @Query("SELECT * FROM budget ORDER BY category") fun budgets(): Flow<List<BudgetEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveBudget(b: BudgetEntity)
    @Query("DELETE FROM budget WHERE category = :category") suspend fun deleteBudget(category: String)
    @Query("SELECT * FROM saving_goal ORDER BY id") fun savingGoals(): Flow<List<SavingGoalEntity>>
    @Insert suspend fun insertSavingGoal(g: SavingGoalEntity): Long
    @Query("UPDATE saving_goal SET savedPaise = :saved WHERE id = :id") suspend fun setSaved(id: Long, saved: Long)
    @Query("DELETE FROM saving_goal WHERE id = :id") suspend fun deleteSavingGoal(id: Long)

    @Query("SELECT * FROM challenge_join ORDER BY id DESC") fun challengeJoins(): Flow<List<ChallengeJoinEntity>>
    @Insert suspend fun insertChallengeJoin(j: ChallengeJoinEntity): Long
    @Query("UPDATE challenge_join SET endedDay = :day WHERE id = :id") suspend fun endChallenge(id: Long, day: Long)
    @Query("SELECT * FROM challenge_check") fun challengeChecks(): Flow<List<ChallengeCheckEntity>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun checkChallenge(c: ChallengeCheckEntity)
    @Query("DELETE FROM challenge_check WHERE joinId = :id AND day = :day") suspend fun uncheckChallenge(id: Long, day: Long)

    // backup
    @Query("SELECT * FROM activity") suspend fun allActivities(): List<ActivityEntity>
    @Query("SELECT * FROM skill") suspend fun allSkills(): List<SkillEntity>
    @Query("SELECT * FROM goal") suspend fun allGoals(): List<GoalEntity>
    @Query("SELECT * FROM goal_check") suspend fun allGoalChecks(): List<GoalCheckEntity>
    @Query("SELECT * FROM habit_check") suspend fun allHabitChecks(): List<HabitCheckEntity>
    @Query("SELECT * FROM task") suspend fun allTasksRaw(): List<TaskEntity>
    @Query("SELECT * FROM task_done") suspend fun allTaskDone(): List<TaskDoneEntity>
    @Query("SELECT * FROM journal") suspend fun allJournal(): List<JournalEntity>
    @Query("SELECT * FROM wellness") suspend fun allWellness(): List<WellnessEntity>
    @Query("SELECT * FROM life_goal") suspend fun allLifeGoals(): List<LifeGoalEntity>
    @Query("SELECT * FROM milestone") suspend fun allMilestones(): List<MilestoneEntity>
    @Query("SELECT * FROM expense") suspend fun allExpenses(): List<ExpenseEntity>
    @Query("SELECT * FROM budget") suspend fun allBudgets(): List<BudgetEntity>
    @Query("SELECT * FROM saving_goal") suspend fun allSavingGoals(): List<SavingGoalEntity>
    @Query("SELECT * FROM challenge_join") suspend fun allChallengeJoins(): List<ChallengeJoinEntity>
    @Query("SELECT * FROM challenge_check") suspend fun allChallengeChecks(): List<ChallengeCheckEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putActivities(x: List<ActivityEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSkills(x: List<SkillEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putGoals(x: List<GoalEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putGoalChecks(x: List<GoalCheckEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putHabits(x: List<HabitEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putHabitChecks(x: List<HabitCheckEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putTasks(x: List<TaskEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putTaskDone(x: List<TaskDoneEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putJournal(x: List<JournalEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWellness(x: List<WellnessEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putLifeGoals(x: List<LifeGoalEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putMilestones(x: List<MilestoneEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putExpenses(x: List<ExpenseEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putBudgets(x: List<BudgetEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSavingGoals(x: List<SavingGoalEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putChallengeJoins(x: List<ChallengeJoinEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putChallengeChecks(x: List<ChallengeCheckEntity>)

    @Query("DELETE FROM activity") suspend fun clearActivities()
    @Query("DELETE FROM skill") suspend fun clearSkills()
    @Query("DELETE FROM goal") suspend fun clearGoals()
    @Query("DELETE FROM goal_check") suspend fun clearChecks()
    @Query("DELETE FROM protected_minutes") suspend fun clearProtected()
    @Query("DELETE FROM habit") suspend fun clearHabits()
    @Query("DELETE FROM habit_check") suspend fun clearHabitChecks()
    @Query("DELETE FROM task") suspend fun clearTasks()
    @Query("DELETE FROM task_done") suspend fun clearTaskDone()
    @Query("DELETE FROM journal") suspend fun clearJournal()
    @Query("DELETE FROM wellness") suspend fun clearWellness()
    @Query("DELETE FROM life_goal") suspend fun clearLifeGoals()
    @Query("DELETE FROM milestone") suspend fun clearMilestones()
    @Query("DELETE FROM expense") suspend fun clearExpenses()
    @Query("DELETE FROM budget") suspend fun clearBudgets()
    @Query("DELETE FROM saving_goal") suspend fun clearSavingGoals()
    @Query("DELETE FROM challenge_join") suspend fun clearChallengeJoins()
    @Query("DELETE FROM challenge_check") suspend fun clearChallengeChecks()
}

data class ActivityRow(val kind: String, val label: String, val day: Long, val minutes: Int)

@Database(
    entities = [
        ActivityEntity::class, SkillEntity::class, GoalEntity::class, GoalCheckEntity::class, ProtectedMinutesEntity::class,
        HabitEntity::class, HabitCheckEntity::class, TaskEntity::class, TaskDoneEntity::class, JournalEntity::class,
        WellnessEntity::class, LifeGoalEntity::class, MilestoneEntity::class, ExpenseEntity::class, BudgetEntity::class,
        SavingGoalEntity::class, ChallengeJoinEntity::class, ChallengeCheckEntity::class,
    ],
    version = 3, exportSchema = true,
)
abstract class GrowthDatabase : RoomDatabase() {
    abstract fun growth(): GrowthDao

    companion object {
        fun create(context: Context): GrowthDatabase =
            Room.databaseBuilder(context, GrowthDatabase::class.java, "seventeenpi-growth.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()

        /** v1 → v2 adds new tables only; every existing row is kept. */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                V2_TABLES.forEach { db.execSQL(it) }
            }
        }

        /** v2 → v3 adds the step count (from the phone's step sensor) to each day. */
        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) { db.execSQL("ALTER TABLE `wellness` ADD COLUMN `steps` INTEGER") }
        }

        val V2_TABLES = listOf(
            "CREATE TABLE IF NOT EXISTS `habit` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `reduce` INTEGER NOT NULL, `mask` INTEGER NOT NULL, `reminderMin` INTEGER, `createdDay` INTEGER NOT NULL, `archivedDay` INTEGER)",
            "CREATE TABLE IF NOT EXISTS `habit_check` (`habitId` INTEGER NOT NULL, `day` INTEGER NOT NULL, PRIMARY KEY(`habitId`, `day`))",
            "CREATE TABLE IF NOT EXISTS `task` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `priority` INTEGER NOT NULL, `startDay` INTEGER NOT NULL, `dueDay` INTEGER, `dueMin` INTEGER, `recurrence` TEXT NOT NULL, `doneOneOff` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `deleted` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `task_done` (`taskId` INTEGER NOT NULL, `day` INTEGER NOT NULL, `at` INTEGER NOT NULL, PRIMARY KEY(`taskId`, `day`))",
            "CREATE TABLE IF NOT EXISTS `journal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `day` INTEGER NOT NULL, `learned` TEXT NOT NULL, `achieved` TEXT NOT NULL, `improve` TEXT NOT NULL, `grateful` TEXT NOT NULL, `tomorrow` TEXT NOT NULL, `mood` INTEGER, `notes` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_journal_day` ON `journal` (`day`)",
            "CREATE TABLE IF NOT EXISTS `wellness` (`day` INTEGER NOT NULL, `water` INTEGER NOT NULL, `sleepMinutes` INTEGER, PRIMARY KEY(`day`))",
            "CREATE TABLE IF NOT EXISTS `life_goal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `area` TEXT NOT NULL, `horizon` TEXT NOT NULL, `why` TEXT NOT NULL, `deadlineDay` INTEGER, `createdDay` INTEGER NOT NULL, `doneDay` INTEGER)",
            "CREATE TABLE IF NOT EXISTS `milestone` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `goalId` INTEGER NOT NULL, `title` TEXT NOT NULL, `doneDay` INTEGER)",
            "CREATE INDEX IF NOT EXISTS `index_milestone_goalId` ON `milestone` (`goalId`)",
            "CREATE TABLE IF NOT EXISTS `expense` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `day` INTEGER NOT NULL, `paise` INTEGER NOT NULL, `category` TEXT NOT NULL, `note` TEXT NOT NULL)",
            "CREATE INDEX IF NOT EXISTS `index_expense_day` ON `expense` (`day`)",
            "CREATE TABLE IF NOT EXISTS `budget` (`category` TEXT NOT NULL, `limitPaise` INTEGER NOT NULL, PRIMARY KEY(`category`))",
            "CREATE TABLE IF NOT EXISTS `saving_goal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `targetPaise` INTEGER NOT NULL, `savedPaise` INTEGER NOT NULL, `createdDay` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `challenge_join` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `challengeKey` TEXT NOT NULL, `startDay` INTEGER NOT NULL, `endedDay` INTEGER)",
            "CREATE TABLE IF NOT EXISTS `challenge_check` (`joinId` INTEGER NOT NULL, `day` INTEGER NOT NULL, PRIMARY KEY(`joinId`, `day`))",
        )
    }
}
