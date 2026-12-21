package com.seventeenpi.data.repositories

import com.seventeenpi.data.db.ActivityEntity
import com.seventeenpi.data.db.ActivityKind
import com.seventeenpi.data.db.GoalCheckEntity
import com.seventeenpi.data.db.GoalEntity
import com.seventeenpi.data.db.GrowthDatabase
import com.seventeenpi.data.db.SkillEntity
import com.seventeenpi.engine.growth.GoalProgress
import com.seventeenpi.engine.growth.GoalWeek
import com.seventeenpi.engine.growth.Week
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate

data class WeekGrowth(
    val focusMinutes: Long = 0,
    val learningMinutes: Long = 0,
    val breathingMinutes: Long = 0,
    val protectedMinutes: Long = 0,
    val protectedMinutesLastWeek: Long = 0,
    val goals: GoalWeek = GoalWeek(null, 0),
)

/** Personal Development data. Only what the user logs; nothing is estimated. */
class GrowthRepository(private val db: GrowthDatabase) {
    private val dao get() = db.growth()

    fun today(): Long = LocalDate.now().toEpochDay()

    /** Numbers for this week (Monday to today). Re-collect after midnight for a new day. */
    fun week(today: Long = today()): Flow<WeekGrowth> {
        val from = Week.start(today)
        val lastFrom = from - 7
        val kinds = dao.minutesByKind(from, today)
        val prot = dao.protectedMinutes(from, today)
        val protLast = dao.protectedMinutes(lastFrom, from - 1)
        val goals = combine(dao.goals(), dao.checks(from, today)) { g, c -> goalWeek(today, g, c.map { it.goalId to it.day }.toSet()) }
        return combine(kinds, prot, protLast, goals) { k, p, pl, gw ->
            fun m(kind: ActivityKind) = (k.firstOrNull { it.kind == kind.name }?.total ?: 0).toLong()
            WeekGrowth(m(ActivityKind.FOCUS), m(ActivityKind.LEARNING), m(ActivityKind.BREATHING), p, pl, gw)
        }
    }

    // --- Activities ---
    suspend fun logActivity(kind: ActivityKind, minutes: Int, label: String = "", startedAt: Long = System.currentTimeMillis()) {
        if (minutes <= 0) return
        dao.insertActivity(ActivityEntity(kind = kind.name, label = label.take(60), day = today(), startedAt = startedAt, minutes = minutes))
    }
    fun minutesPerDay(kind: ActivityKind, today: Long = today()) =
        dao.minutesByDay(kind.name, Week.start(today), today).map { rows -> rows.associate { it.day to it.total } }
    fun learningThisWeek(today: Long = today()) =
        dao.learningByLabel(Week.start(today), today).map { rows -> rows.associate { it.label to it.total } }

    // --- Skills ---
    val skills: Flow<List<SkillEntity>> get() = dao.skills()
    suspend fun addSkill(name: String) { name.trim().take(40).takeIf { it.isNotEmpty() }?.let { dao.insertSkill(SkillEntity(name = it, createdDay = today())) } }
    suspend fun deleteSkill(id: Long) = dao.deleteSkill(id)

    // --- Goals ---
    val activeGoals: Flow<List<GoalEntity>> get() = dao.goals().map { gs -> gs.filter { it.removedDay == null } }
    fun checksThisWeek(today: Long = today()) = dao.checks(Week.start(today), today).map { c -> c.map { it.goalId to it.day }.toSet() }
    suspend fun addGoal(title: String) { title.trim().take(60).takeIf { it.isNotEmpty() }?.let { dao.insertGoal(GoalEntity(title = it, createdDay = today())) } }
    suspend fun removeGoal(id: Long) = dao.removeGoal(id, today())
    suspend fun setDone(goalId: Long, done: Boolean, day: Long = today()) =
        if (done) dao.check(GoalCheckEntity(goalId, day)) else dao.uncheck(goalId, day)

    // --- Protected time (called once a minute by the VPN service) ---
    suspend fun addProtectedMinute() {
        val d = today()
        dao.ensureDay(d)
        dao.addMinute(d)
    }

    suspend fun clear() {
        dao.clearActivities(); dao.clearSkills(); dao.clearGoals(); dao.clearChecks(); dao.clearProtected()
    }

    companion object {
        fun goalWeek(today: Long, goals: List<GoalEntity>, checks: Set<Pair<Long, Long>>): GoalWeek =
            GoalProgress.week(
                today,
                { day -> goals.filter { it.createdDay <= day && (it.removedDay == null || day < it.removedDay) }.map { it.id }.toSet() },
                checks,
            )
    }
}
