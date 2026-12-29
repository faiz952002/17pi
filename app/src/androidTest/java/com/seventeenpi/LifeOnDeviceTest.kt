package com.seventeenpi

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seventeenpi.data.db.GrowthDatabase
import com.seventeenpi.data.db.HabitEntity
import com.seventeenpi.data.db.JournalEntity
import com.seventeenpi.data.db.LifeGoalEntity
import com.seventeenpi.data.db.TaskEntity
import com.seventeenpi.data.repositories.GrowthRepository
import com.seventeenpi.data.repositories.LifeRepository
import com.seventeenpi.data.db.ActivityKind
import com.seventeenpi.engine.growth.Days
import com.seventeenpi.engine.growth.Recurrence
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Personal Development v2 on a real Android runtime: migration keeps old data, CRUD works, backup restores. */
@RunWith(AndroidJUnit4::class)
class LifeOnDeviceTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    @Test fun migrationFromVersion1KeepsData() = runBlocking {
        val name = "migration-test.db"
        ctx.deleteDatabase(name)
        val f: File = ctx.getDatabasePath(name).also { it.parentFile?.mkdirs() }
        // the exact version-1 tables, with one row each
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(f, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `activity` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `kind` TEXT NOT NULL, `label` TEXT NOT NULL, `day` INTEGER NOT NULL, `startedAt` INTEGER NOT NULL, `minutes` INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_day` ON `activity` (`day`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `skill` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdDay` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `goal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `createdDay` INTEGER NOT NULL, `removedDay` INTEGER)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `goal_check` (`goalId` INTEGER NOT NULL, `day` INTEGER NOT NULL, PRIMARY KEY(`goalId`, `day`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `protected_minutes` (`day` INTEGER NOT NULL, `minutes` INTEGER NOT NULL, PRIMARY KEY(`day`))")
            db.execSQL("INSERT INTO activity (kind, label, day, startedAt, minutes) VALUES ('FOCUS', '', 20000, 1, 25)")
            db.execSQL("INSERT INTO goal (title, createdDay) VALUES ('Old goal', 20000)")
            db.version = 1
        }
        val room = Room.databaseBuilder(ctx, GrowthDatabase::class.java, name).addMigrations(GrowthDatabase.MIGRATION_1_2, GrowthDatabase.MIGRATION_2_3).build()
        try {
            assertEquals(1, room.growth().allActivities().size)
            assertEquals("Old goal", room.growth().allGoals().single().title)
            // the new tables work
            val life = LifeRepository(room)
            life.saveHabit(HabitEntity(0, "Read", "Learning", false, Days.EVERY_DAY, null, 0, null))
            assertEquals(1, life.habits.first().size)
        } finally { room.close(); ctx.deleteDatabase(name) }
    }

    @Test fun habitsTasksJournalGoalsMoneyAndBackup() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ctx, GrowthDatabase::class.java).build()
        val life = LifeRepository(db)
        val today = life.today()
        val hid = life.saveHabit(HabitEntity(0, " Drink water ", "Health", false, Days.EVERY_DAY, 8 * 60, 0, null))
        life.setHabitDone(hid, true); life.setHabitDone(hid, true) // no duplicate
        assertEquals(1, life.habitChecks(today, today).first().size)
        assertEquals("Drink water", life.habits.first().single().name)

        val tid = life.saveTask(TaskEntity(0, "Call mom", 1, today, today, null, Recurrence.NONE.name, false, 0, false))
        val task = life.tasks.first().single { it.id == tid }
        life.setTaskDone(task, true)
        assertTrue(life.tasks.first().single { it.id == tid }.doneOneOff)
        assertEquals(1, life.taskDone(today, today).first().size)

        life.saveJournal(JournalEntity(0, today, "Kotlin", "Finished", "", "Family", "Gym", 4, "", 0))
        life.saveJournal(JournalEntity(0, today, "Kotlin flows", "Finished", "", "Family", "Gym", 5, "", 0)) // same day: replaced
        assertEquals(1, life.journal.first().size)
        assertEquals(5, life.journalFor(today)?.mood)

        val gid = life.saveLifeGoal(LifeGoalEntity(0, "Run 5 km", "Health", "MONTH", "", today + 30, 0, null))
        life.addMilestone(gid, "Run 1 km"); life.addMilestone(gid, "  ")
        assertEquals(1, life.milestones.first().size)

        life.addExpense(25_000, "Food", "lunch")
        life.setBudget("Food", 500_000)
        life.addSavingGoal("Laptop", 4_000_000)
        life.addWater(3); life.addWater(-1)
        assertEquals(2, life.wellness(today, today).first().single().water)
        val jid = life.joinChallenge("read7"); life.setChallengeDone(jid, true)
        GrowthRepository(db).logActivity(ActivityKind.WORKOUT, 20, "Walk")

        val backup = life.exportJson()
        db.close()

        val fresh = Room.inMemoryDatabaseBuilder(ctx, GrowthDatabase::class.java).build()
        val restored = LifeRepository(fresh)
        assertTrue(restored.importJson(backup) > 10)
        assertEquals("Drink water", restored.habits.first().single().name)
        assertEquals("Kotlin flows", restored.journalFor(today)?.learned)
        assertEquals(1, restored.expenses(today, today).first().size)
        assertEquals(1, restored.challengeChecks.first().size)
        assertEquals(1, fresh.growth().allActivities().size)
        // restoring twice does not duplicate
        restored.importJson(backup)
        assertEquals(1, restored.journal.first().size)
        assertEquals(1, restored.expenses(today, today).first().size)

        restored.deleteLifeGoal(restored.lifeGoals.first().single().id)
        assertTrue(restored.milestones.first().isEmpty())
        restored.clear()
        assertTrue(restored.habits.first().isEmpty())
        assertNull(restored.journalFor(today))
        fresh.close()
    }

    @Test fun badBackupIsRefused() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ctx, GrowthDatabase::class.java).build()
        val r = runCatching { LifeRepository(db).importJson("{\"app\":\"other\"}") }
        assertNotNull(r.exceptionOrNull())
        db.close()
    }
}
