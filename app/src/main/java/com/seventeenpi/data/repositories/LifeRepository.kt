package com.seventeenpi.data.repositories

import android.content.Context
import com.seventeenpi.data.db.ActivityEntity
import com.seventeenpi.data.db.BudgetEntity
import com.seventeenpi.data.db.ChallengeCheckEntity
import com.seventeenpi.data.db.ChallengeJoinEntity
import com.seventeenpi.data.db.ExpenseEntity
import com.seventeenpi.data.db.GoalCheckEntity
import com.seventeenpi.data.db.GoalEntity
import com.seventeenpi.data.db.GrowthDatabase
import com.seventeenpi.data.db.HabitCheckEntity
import com.seventeenpi.data.db.HabitEntity
import com.seventeenpi.data.db.JournalEntity
import com.seventeenpi.data.db.LifeGoalEntity
import com.seventeenpi.data.db.MilestoneEntity
import com.seventeenpi.data.db.SavingGoalEntity
import com.seventeenpi.data.db.SkillEntity
import com.seventeenpi.data.db.TaskDoneEntity
import com.seventeenpi.data.db.TaskEntity
import com.seventeenpi.data.db.WellnessEntity
import com.seventeenpi.engine.growth.Recurrence
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Habits, tasks, journal, wellness, life goals, money and challenges. Only what the person enters; all on this phone. */
class LifeRepository(private val db: GrowthDatabase) {
    private val dao get() = db.growth()
    fun today(): Long = LocalDate.now().toEpochDay()

    // ───── Habits ─────
    val habits: Flow<List<HabitEntity>> get() = dao.habits()
    fun habitChecks(from: Long, to: Long) = dao.habitChecks(from, to)
    suspend fun saveHabit(h: HabitEntity): Long {
        val clean = h.copy(name = h.name.trim().take(50), category = h.category.trim().take(30).ifEmpty { "General" })
        require(clean.name.isNotEmpty()) { "Name the habit" }
        require(clean.mask != 0) { "Choose at least one day" }
        return if (clean.id == 0L) dao.insertHabit(clean.copy(createdDay = today())) else { dao.updateHabit(clean); clean.id }
    }
    suspend fun archiveHabit(id: Long) = dao.archiveHabit(id, today())
    suspend fun setHabitDone(id: Long, done: Boolean, day: Long = today()) =
        if (done) dao.checkHabit(HabitCheckEntity(id, day)) else dao.uncheckHabit(id, day)

    // ───── Tasks ─────
    val tasks: Flow<List<TaskEntity>> get() = dao.tasks()
    fun taskDone(from: Long, to: Long) = dao.taskDone(from, to)
    suspend fun saveTask(t: TaskEntity): Long {
        val clean = t.copy(title = t.title.trim().take(120), priority = t.priority.coerceIn(0, 2))
        require(clean.title.isNotEmpty()) { "Write the task" }
        return if (clean.id == 0L) dao.insertTask(clean.copy(createdAt = System.currentTimeMillis())) else { dao.updateTask(clean); clean.id }
    }
    suspend fun deleteTask(t: TaskEntity) = dao.updateTask(t.copy(deleted = true))
    suspend fun setTaskDone(t: TaskEntity, done: Boolean, day: Long = today()) {
        if (done) dao.insertTaskDone(TaskDoneEntity(t.id, day, System.currentTimeMillis())) else dao.deleteTaskDone(t.id, day)
        if (Recurrence.valueOf(t.recurrence) == Recurrence.NONE) dao.updateTask(t.copy(doneOneOff = done))
    }

    // ───── Journal ─────
    val journal: Flow<List<JournalEntity>> get() = dao.journal()
    suspend fun journalFor(day: Long) = dao.journalFor(day)
    suspend fun saveJournal(j: JournalEntity) {
        fun c(s: String) = s.trim().take(4000)
        val existing = dao.journalFor(j.day)
        dao.saveJournal(j.copy(id = existing?.id ?: j.id, learned = c(j.learned), achieved = c(j.achieved), improve = c(j.improve),
            grateful = c(j.grateful), tomorrow = c(j.tomorrow), notes = c(j.notes), mood = j.mood?.coerceIn(1, 5), updatedAt = System.currentTimeMillis()))
    }
    suspend fun deleteJournal(id: Long) = dao.deleteJournal(id)

    // ───── Wellness (entered by the person) ─────
    fun wellness(from: Long, to: Long) = dao.wellness(from, to)
    suspend fun addWater(delta: Int, day: Long = today()) {
        val w = dao.wellnessFor(day) ?: WellnessEntity(day, 0, null)
        dao.saveWellness(w.copy(water = (w.water + delta).coerceIn(0, 40)))
    }
    suspend fun addSteps(delta: Int, day: Long = today()) {
        if (delta <= 0) return
        val w = dao.wellnessFor(day) ?: WellnessEntity(day, 0, null)
        dao.saveWellness(w.copy(steps = ((w.steps ?: 0) + delta).coerceAtMost(200_000)))
    }
    suspend fun setSleep(minutes: Int?, day: Long = today()) {
        val w = dao.wellnessFor(day) ?: WellnessEntity(day, 0, null)
        dao.saveWellness(w.copy(sleepMinutes = minutes?.coerceIn(0, 24 * 60)))
    }

    // ───── Life goals ─────
    val lifeGoals: Flow<List<LifeGoalEntity>> get() = dao.lifeGoals()
    val milestones: Flow<List<MilestoneEntity>> get() = dao.milestones()
    suspend fun saveLifeGoal(g: LifeGoalEntity): Long {
        val clean = g.copy(title = g.title.trim().take(100), why = g.why.trim().take(500))
        require(clean.title.isNotEmpty()) { "Name the goal" }
        return if (clean.id == 0L) dao.insertLifeGoal(clean.copy(createdDay = today())) else { dao.updateLifeGoal(clean); clean.id }
    }
    suspend fun setLifeGoalDone(g: LifeGoalEntity, done: Boolean) = dao.updateLifeGoal(g.copy(doneDay = if (done) today() else null))
    suspend fun deleteLifeGoal(id: Long) = db.withTransaction { dao.deleteMilestonesOf(id); dao.deleteLifeGoal(id) }
    suspend fun addMilestone(goalId: Long, title: String) { title.trim().take(100).takeIf { it.isNotEmpty() }?.let { dao.insertMilestone(MilestoneEntity(goalId = goalId, title = it, doneDay = null)) } }
    suspend fun setMilestoneDone(id: Long, done: Boolean) = dao.setMilestoneDone(id, if (done) today() else null)
    suspend fun deleteMilestone(id: Long) = dao.deleteMilestone(id)

    // ───── Money ─────
    fun expenses(from: Long, to: Long) = dao.expenses(from, to)
    val budgets: Flow<List<BudgetEntity>> get() = dao.budgets()
    val savingGoals: Flow<List<SavingGoalEntity>> get() = dao.savingGoals()
    suspend fun addExpense(paise: Long, category: String, note: String, day: Long = today()) {
        require(paise > 0) { "Enter an amount" }
        dao.insertExpense(ExpenseEntity(day = day, paise = paise, category = category.trim().take(30).ifEmpty { "Other" }, note = note.trim().take(100)))
    }
    suspend fun deleteExpense(id: Long) = dao.deleteExpense(id)
    suspend fun setBudget(category: String, limitPaise: Long?) {
        val c = category.trim().take(30); if (c.isEmpty()) return
        if (limitPaise == null || limitPaise <= 0) dao.deleteBudget(c) else dao.saveBudget(BudgetEntity(c, limitPaise))
    }
    suspend fun addSavingGoal(title: String, targetPaise: Long) {
        val t = title.trim().take(60); require(t.isNotEmpty() && targetPaise > 0) { "Name the goal and its amount" }
        dao.insertSavingGoal(SavingGoalEntity(title = t, targetPaise = targetPaise, savedPaise = 0, createdDay = today()))
    }
    suspend fun setSaved(id: Long, savedPaise: Long) = dao.setSaved(id, savedPaise.coerceAtLeast(0))
    suspend fun deleteSavingGoal(id: Long) = dao.deleteSavingGoal(id)

    // ───── Challenges ─────
    val challengeJoins: Flow<List<ChallengeJoinEntity>> get() = dao.challengeJoins()
    val challengeChecks: Flow<List<ChallengeCheckEntity>> get() = dao.challengeChecks()
    suspend fun joinChallenge(key: String) = dao.insertChallengeJoin(ChallengeJoinEntity(challengeKey = key, startDay = today(), endedDay = null))
    suspend fun endChallenge(id: Long) = dao.endChallenge(id, today())
    suspend fun setChallengeDone(joinId: Long, done: Boolean, day: Long = today()) =
        if (done) dao.checkChallenge(ChallengeCheckEntity(joinId, day)) else dao.uncheckChallenge(joinId, day)

    // ───── Activity history ─────
    fun activities(from: Long, to: Long) = dao.activitiesBetween(from, to)
    fun focusMinutesTotal() = dao.focusMinutesTotal()

    // ───── Backup: one JSON file the person saves where they choose ─────
    private val _lastBackup = MutableStateFlow<String?>(null)
    val lastBackup: StateFlow<String?> = _lastBackup

    suspend fun exportJson(): String {
        val o = JSONObject().put("app", "17pi-growth").put("version", 2).put("exportedAt", System.currentTimeMillis())
        fun <T> arr(list: List<T>, f: (T) -> JSONObject) = JSONArray().also { a -> list.forEach { a.put(f(it)) } }
        o.put("activity", arr(dao.allActivities()) { JSONObject().put("id", it.id).put("kind", it.kind).put("label", it.label).put("day", it.day).put("startedAt", it.startedAt).put("minutes", it.minutes) })
        o.put("skill", arr(dao.allSkills()) { JSONObject().put("id", it.id).put("name", it.name).put("createdDay", it.createdDay) })
        o.put("goal", arr(dao.allGoals()) { JSONObject().put("id", it.id).put("title", it.title).put("createdDay", it.createdDay).put("removedDay", it.removedDay ?: JSONObject.NULL) })
        o.put("goal_check", arr(dao.allGoalChecks()) { JSONObject().put("goalId", it.goalId).put("day", it.day) })
        o.put("habit", arr(dao.allHabits()) { JSONObject().put("id", it.id).put("name", it.name).put("category", it.category).put("reduce", it.reduce).put("mask", it.mask).put("reminderMin", it.reminderMin ?: JSONObject.NULL).put("createdDay", it.createdDay).put("archivedDay", it.archivedDay ?: JSONObject.NULL) })
        o.put("habit_check", arr(dao.allHabitChecks()) { JSONObject().put("habitId", it.habitId).put("day", it.day) })
        o.put("task", arr(dao.allTasksRaw()) { JSONObject().put("id", it.id).put("title", it.title).put("priority", it.priority).put("startDay", it.startDay).put("dueDay", it.dueDay ?: JSONObject.NULL).put("dueMin", it.dueMin ?: JSONObject.NULL).put("recurrence", it.recurrence).put("doneOneOff", it.doneOneOff).put("createdAt", it.createdAt).put("deleted", it.deleted) })
        o.put("task_done", arr(dao.allTaskDone()) { JSONObject().put("taskId", it.taskId).put("day", it.day).put("at", it.at) })
        o.put("journal", arr(dao.allJournal()) { JSONObject().put("id", it.id).put("day", it.day).put("learned", it.learned).put("achieved", it.achieved).put("improve", it.improve).put("grateful", it.grateful).put("tomorrow", it.tomorrow).put("mood", it.mood ?: JSONObject.NULL).put("notes", it.notes).put("updatedAt", it.updatedAt) })
        o.put("wellness", arr(dao.allWellness()) { JSONObject().put("day", it.day).put("water", it.water).put("sleepMinutes", it.sleepMinutes ?: JSONObject.NULL).put("steps", it.steps ?: JSONObject.NULL) })
        o.put("life_goal", arr(dao.allLifeGoals()) { JSONObject().put("id", it.id).put("title", it.title).put("area", it.area).put("horizon", it.horizon).put("why", it.why).put("deadlineDay", it.deadlineDay ?: JSONObject.NULL).put("createdDay", it.createdDay).put("doneDay", it.doneDay ?: JSONObject.NULL) })
        o.put("milestone", arr(dao.allMilestones()) { JSONObject().put("id", it.id).put("goalId", it.goalId).put("title", it.title).put("doneDay", it.doneDay ?: JSONObject.NULL) })
        o.put("expense", arr(dao.allExpenses()) { JSONObject().put("id", it.id).put("day", it.day).put("paise", it.paise).put("category", it.category).put("note", it.note) })
        o.put("budget", arr(dao.allBudgets()) { JSONObject().put("category", it.category).put("limitPaise", it.limitPaise) })
        o.put("saving_goal", arr(dao.allSavingGoals()) { JSONObject().put("id", it.id).put("title", it.title).put("targetPaise", it.targetPaise).put("savedPaise", it.savedPaise).put("createdDay", it.createdDay) })
        o.put("challenge_join", arr(dao.allChallengeJoins()) { JSONObject().put("id", it.id).put("challengeKey", it.challengeKey).put("startDay", it.startDay).put("endedDay", it.endedDay ?: JSONObject.NULL) })
        o.put("challenge_check", arr(dao.allChallengeChecks()) { JSONObject().put("joinId", it.joinId).put("day", it.day) })
        return o.toString()
    }

    /** Restores a backup: rows with the same id are replaced, nothing else is deleted. Returns the number of rows read. */
    suspend fun importJson(text: String): Int {
        val o = JSONObject(text)
        require(o.optString("app") == "17pi-growth") { "This is not a 17π Personal Development backup" }
        fun list(name: String) = o.optJSONArray(name) ?: JSONArray()
        fun <T> rows(name: String, f: (JSONObject) -> T): List<T> = list(name).let { a -> (0 until a.length()).map { f(a.getJSONObject(it)) } }
        fun JSONObject.lOrNull(k: String) = if (isNull(k) || !has(k)) null else getLong(k)
        fun JSONObject.iOrNull(k: String) = if (isNull(k) || !has(k)) null else getInt(k)
        var n = 0
        db.withTransaction {
            rows("activity") { ActivityEntity(it.getLong("id"), it.getString("kind"), it.optString("label"), it.getLong("day"), it.getLong("startedAt"), it.getInt("minutes")) }.also { n += it.size; dao.putActivities(it) }
            rows("skill") { SkillEntity(it.getLong("id"), it.getString("name"), it.getLong("createdDay")) }.also { n += it.size; dao.putSkills(it) }
            rows("goal") { GoalEntity(it.getLong("id"), it.getString("title"), it.getLong("createdDay"), it.lOrNull("removedDay")) }.also { n += it.size; dao.putGoals(it) }
            rows("goal_check") { GoalCheckEntity(it.getLong("goalId"), it.getLong("day")) }.also { n += it.size; dao.putGoalChecks(it) }
            rows("habit") { HabitEntity(it.getLong("id"), it.getString("name"), it.getString("category"), it.getBoolean("reduce"), it.getInt("mask"), it.iOrNull("reminderMin"), it.getLong("createdDay"), it.lOrNull("archivedDay")) }.also { n += it.size; dao.putHabits(it) }
            rows("habit_check") { HabitCheckEntity(it.getLong("habitId"), it.getLong("day")) }.also { n += it.size; dao.putHabitChecks(it) }
            rows("task") { TaskEntity(it.getLong("id"), it.getString("title"), it.getInt("priority"), it.getLong("startDay"), it.lOrNull("dueDay"), it.iOrNull("dueMin"), it.getString("recurrence"), it.getBoolean("doneOneOff"), it.getLong("createdAt"), it.getBoolean("deleted")) }.also { n += it.size; dao.putTasks(it) }
            rows("task_done") { TaskDoneEntity(it.getLong("taskId"), it.getLong("day"), it.getLong("at")) }.also { n += it.size; dao.putTaskDone(it) }
            rows("journal") { JournalEntity(it.getLong("id"), it.getLong("day"), it.optString("learned"), it.optString("achieved"), it.optString("improve"), it.optString("grateful"), it.optString("tomorrow"), it.iOrNull("mood"), it.optString("notes"), it.getLong("updatedAt")) }.also { n += it.size; dao.putJournal(it) }
            rows("wellness") { WellnessEntity(it.getLong("day"), it.getInt("water"), it.iOrNull("sleepMinutes"), it.iOrNull("steps")) }.also { n += it.size; dao.putWellness(it) }
            rows("life_goal") { LifeGoalEntity(it.getLong("id"), it.getString("title"), it.getString("area"), it.getString("horizon"), it.optString("why"), it.lOrNull("deadlineDay"), it.getLong("createdDay"), it.lOrNull("doneDay")) }.also { n += it.size; dao.putLifeGoals(it) }
            rows("milestone") { MilestoneEntity(it.getLong("id"), it.getLong("goalId"), it.getString("title"), it.lOrNull("doneDay")) }.also { n += it.size; dao.putMilestones(it) }
            rows("expense") { ExpenseEntity(it.getLong("id"), it.getLong("day"), it.getLong("paise"), it.getString("category"), it.optString("note")) }.also { n += it.size; dao.putExpenses(it) }
            rows("budget") { BudgetEntity(it.getString("category"), it.getLong("limitPaise")) }.also { n += it.size; dao.putBudgets(it) }
            rows("saving_goal") { SavingGoalEntity(it.getLong("id"), it.getString("title"), it.getLong("targetPaise"), it.getLong("savedPaise"), it.getLong("createdDay")) }.also { n += it.size; dao.putSavingGoals(it) }
            rows("challenge_join") { ChallengeJoinEntity(it.getLong("id"), it.getString("challengeKey"), it.getLong("startDay"), it.lOrNull("endedDay")) }.also { n += it.size; dao.putChallengeJoins(it) }
            rows("challenge_check") { ChallengeCheckEntity(it.getLong("joinId"), it.getLong("day")) }.also { n += it.size; dao.putChallengeChecks(it) }
        }
        return n
    }

    suspend fun clear() = db.withTransaction {
        dao.clearHabits(); dao.clearHabitChecks(); dao.clearTasks(); dao.clearTaskDone(); dao.clearJournal(); dao.clearWellness()
        dao.clearLifeGoals(); dao.clearMilestones(); dao.clearExpenses(); dao.clearBudgets(); dao.clearSavingGoals()
        dao.clearChallengeJoins(); dao.clearChallengeChecks()
    }
}

/** Personalisation and daily targets (SharedPreferences, this phone only). */
class LifePrefs(context: Context) {
    private val p = context.getSharedPreferences("life_prefs", Context.MODE_PRIVATE)
    data class Values(
        val name: String = "", val focusTarget: Int = 60, val learningTarget: Int = 30, val wellbeingTarget: Int = 20,
        val waterTarget: Int = 8, val interests: Set<String> = emptySet(), val careerGoal: String = "", val vision: String = "",
        val purpose: String = "", val remindHabits: Boolean = true, val remindTasks: Boolean = true, val remindJournal: Boolean = false,
        val journalReminderMin: Int = 21 * 60, val readAloud: Boolean = true, val coachConsent: Boolean = false,
        val lockJournal: Boolean = false, val weeklyReport: Boolean = true, val steps: Boolean = false, val stepTarget: Int = 6000,
    )
    private val _values = MutableStateFlow(read())
    val values: StateFlow<Values> = _values
    private fun read() = Values(
        p.getString("name", "") ?: "", p.getInt("focus", 60), p.getInt("learn", 30), p.getInt("well", 20), p.getInt("water", 8),
        p.getStringSet("interests", emptySet()) ?: emptySet(), p.getString("career", "") ?: "", p.getString("vision", "") ?: "",
        p.getString("purpose", "") ?: "", p.getBoolean("rHabits", true), p.getBoolean("rTasks", true), p.getBoolean("rJournal", false),
        p.getInt("rJournalMin", 21 * 60), p.getBoolean("readAloud", true), p.getBoolean("coachConsent", false),
        p.getBoolean("lockJournal", false), p.getBoolean("weekly", true), p.getBoolean("steps", false), p.getInt("stepTarget", 6000),
    )
    fun update(f: (Values) -> Values) {
        val v = f(_values.value)
        p.edit().putString("name", v.name.take(40)).putInt("focus", v.focusTarget.coerceIn(0, 600)).putInt("learn", v.learningTarget.coerceIn(0, 600))
            .putInt("well", v.wellbeingTarget.coerceIn(0, 600)).putInt("water", v.waterTarget.coerceIn(0, 30)).putStringSet("interests", v.interests)
            .putString("career", v.careerGoal.take(60)).putString("vision", v.vision.take(1000)).putString("purpose", v.purpose.take(1000))
            .putBoolean("rHabits", v.remindHabits).putBoolean("rTasks", v.remindTasks).putBoolean("rJournal", v.remindJournal)
            .putInt("rJournalMin", v.journalReminderMin).putBoolean("readAloud", v.readAloud).putBoolean("coachConsent", v.coachConsent)
            .putBoolean("lockJournal", v.lockJournal).putBoolean("weekly", v.weeklyReport).putBoolean("steps", v.steps).putInt("stepTarget", v.stepTarget.coerceIn(500, 50_000)).apply()
        _values.value = read()
    }
}
