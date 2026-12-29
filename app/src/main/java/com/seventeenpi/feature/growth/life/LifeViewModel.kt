package com.seventeenpi.feature.growth.life

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seventeenpi.container
import com.seventeenpi.data.db.ActivityKind
import com.seventeenpi.data.db.ActivityRow
import com.seventeenpi.data.db.BudgetEntity
import com.seventeenpi.data.db.ChallengeCheckEntity
import com.seventeenpi.data.db.ChallengeJoinEntity
import com.seventeenpi.data.db.ExpenseEntity
import com.seventeenpi.data.db.HabitCheckEntity
import com.seventeenpi.data.db.HabitEntity
import com.seventeenpi.data.db.JournalEntity
import com.seventeenpi.data.db.LifeGoalEntity
import com.seventeenpi.data.db.MilestoneEntity
import com.seventeenpi.data.db.SavingGoalEntity
import com.seventeenpi.data.db.TaskDoneEntity
import com.seventeenpi.data.db.TaskEntity
import com.seventeenpi.data.db.WellnessEntity
import com.seventeenpi.data.repositories.LifePrefs
import com.seventeenpi.engine.growth.Days
import com.seventeenpi.engine.growth.GrowthScore
import com.seventeenpi.engine.growth.HabitStats
import com.seventeenpi.engine.growth.Months
import com.seventeenpi.engine.growth.Recurrence
import com.seventeenpi.engine.growth.TaskRules
import com.seventeenpi.engine.growth.Week
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Everything recorded, for the last ~6 months (enough for every chart and streak shown). */
data class LifeData(
    val today: Long = LocalDate.now().toEpochDay(),
    val habits: List<HabitEntity> = emptyList(),
    val habitChecks: Map<Long, Set<Long>> = emptyMap(),
    val tasks: List<TaskEntity> = emptyList(),
    val taskDone: Map<Long, Set<Long>> = emptyMap(),
    val doneByDay: Map<Long, Int> = emptyMap(),
    val journal: List<JournalEntity> = emptyList(),
    val wellness: Map<Long, WellnessEntity> = emptyMap(),
    val lifeGoals: List<LifeGoalEntity> = emptyList(),
    val milestones: List<MilestoneEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val savingGoals: List<SavingGoalEntity> = emptyList(),
    val joins: List<ChallengeJoinEntity> = emptyList(),
    val challengeChecks: Map<Long, Set<Long>> = emptyMap(),
    val activities: List<ActivityRow> = emptyList(),
    val prefs: LifePrefs.Values = LifePrefs.Values(),
) {
    fun minutes(kind: ActivityKind, from: Long, to: Long): Long = activities.filter { it.kind == kind.name && it.day in from..to }.sumOf { it.minutes.toLong() }
    fun minutesByDay(kinds: Set<ActivityKind>, from: Long, to: Long): Map<Long, Int> =
        activities.filter { a -> kinds.any { it.name == a.kind } && a.day in from..to }.groupBy { it.day }.mapValues { e -> e.value.sumOf { it.minutes } }

    /** Tasks shown on [day]: recurring ones on matching days; one-off ones on their day, overdue ones today, done ones on the day done. */
    fun tasksFor(day: Long): List<TaskEntity> = tasks.filter { t ->
        val rec = runCatching { Recurrence.valueOf(t.recurrence) }.getOrDefault(Recurrence.NONE)
        if (rec != Recurrence.NONE) TaskRules.isDue(day, t.startDay, rec, t.dueDay, false)
        else when {
            t.doneOneOff -> day in (taskDone[t.id] ?: emptySet())
            day > today -> t.dueDay == day
            day == today -> t.dueDay == null || t.dueDay <= day
            else -> t.dueDay == day
        }
    }
    fun isTaskDone(t: TaskEntity, day: Long) = day in (taskDone[t.id] ?: emptySet())

    /** Habits scheduled today, and how many were checked. */
    fun habitsToday(): Pair<Int, Int> {
        val due = habits.filter { Days.isOn(it.mask, today) }
        return due.size to due.count { today in (habitChecks[it.id] ?: emptySet()) }
    }

    fun habitWeekPercent(from: Long = Week.start(today), to: Long = today): Int? {
        var s = 0; var d = 0
        habits.forEach { h -> val r = HabitStats.range(from, to, today, h.createdDay, h.mask, habitChecks[h.id] ?: emptySet()); s += r.scheduled; d += r.done }
        return if (s == 0) null else (100.0 * d / s).toInt()
    }

    /** Today's progress: habits and tasks due today that are done (null when nothing is planned). */
    fun todayPercent(): Int? {
        val (hd, hc) = habitsToday()
        val ts = tasksFor(today); val td = ts.count { isTaskDone(it, today) }
        val total = hd + ts.size
        return if (total == 0) null else (100.0 * (hc + td) / total).toInt()
    }

    /** Longest current streak among habits. */
    fun bestCurrentStreak(): Int = habits.maxOfOrNull { HabitStats.streak(today, it.createdDay, it.mask, habitChecks[it.id] ?: emptySet()) } ?: 0

    fun growthScore(goalPercent: Int?, from: Long = Week.start(today), to: Long = today): Int? {
        val days = (to - from + 1)
        // nothing recorded at all in the period: no score (not a discouraging 0)
        if (habitWeekPercent(from, to) == null && goalPercent == null && activities.none { it.day in from..to }) return null
        return GrowthScore.score(GrowthScore.Inputs(
            habitWeekPercent(from, to), goalPercent,
            minutes(ActivityKind.FOCUS, from, to), prefs.focusTarget * days,
            minutes(ActivityKind.LEARNING, from, to) + minutes(ActivityKind.READING, from, to), prefs.learningTarget * days,
            minutes(ActivityKind.BREATHING, from, to) + minutes(ActivityKind.MEDITATION, from, to) + minutes(ActivityKind.WORKOUT, from, to), prefs.wellbeingTarget * days,
        ))
    }

    fun monthSpent(day: Long = today): Long = expenses.filter { it.day in Months.start(day)..Months.end(day) }.sumOf { it.paise }
}

@OptIn(ExperimentalCoroutinesApi::class)
class LifeViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    private val r = c.life
    private val day = MutableStateFlow(LocalDate.now().toEpochDay())
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message
    fun say(m: String) { _message.value = m }
    fun consumeMessage() { _message.value = null }

    val data: StateFlow<LifeData> = day.flatMapLatest { today ->
        val from = today - 190
        val a: Flow<Triple<List<HabitEntity>, List<HabitCheckEntity>, List<TaskEntity>>> =
            combine(r.habits, r.habitChecks(from, today), r.tasks) { h, hc, t -> Triple(h, hc, t) }
        val b = combine(r.taskDone(from, today + 400), r.journal, r.wellness(from, today), r.lifeGoals, r.milestones) { td, j, w, g, m -> listOf(td, j, w, g, m) }
        val m = combine(r.expenses(from, today), r.budgets, r.savingGoals, r.challengeJoins, r.challengeChecks) { e, bu, s, cj, cc -> listOf(e, bu, s, cj, cc) }
        val act = combine(r.activities(from, today), c.lifePrefs.values) { x, p -> x to p }
        combine(a, b, m, act) { (h, hc, t), bl, ml, (x, p) ->
            @Suppress("UNCHECKED_CAST")
            val td = bl[0] as List<TaskDoneEntity>
            @Suppress("UNCHECKED_CAST")
            LifeData(
                today = today, habits = h,
                habitChecks = hc.groupBy { it.habitId }.mapValues { e -> e.value.map { it.day }.toSet() },
                tasks = t, taskDone = td.groupBy { it.taskId }.mapValues { e -> e.value.map { it.day }.toSet() },
                doneByDay = td.groupBy { it.day }.mapValues { it.value.size },
                journal = bl[1] as List<JournalEntity>,
                wellness = (bl[2] as List<WellnessEntity>).associateBy { it.day },
                lifeGoals = bl[3] as List<LifeGoalEntity>, milestones = bl[4] as List<MilestoneEntity>,
                expenses = ml[0] as List<ExpenseEntity>, budgets = ml[1] as List<BudgetEntity>, savingGoals = ml[2] as List<SavingGoalEntity>,
                joins = ml[3] as List<ChallengeJoinEntity>,
                challengeChecks = (ml[4] as List<ChallengeCheckEntity>).groupBy { it.joinId }.mapValues { e -> e.value.map { it.day }.toSet() },
                activities = x, prefs = p,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LifeData())

    fun refresh() { day.value = LocalDate.now().toEpochDay() }

    private fun act(ok: String? = null, block: suspend () -> Unit) = viewModelScope.launch {
        runCatching { block() }.onSuccess { if (ok != null) say(ok); runCatching { com.seventeenpi.feature.growth.ProgressWidget.updateAll(getApplication()) } }
            .onFailure { say(it.message ?: "Could not save") }
    }

    // habits
    fun saveHabit(h: HabitEntity) = act("Habit saved") { r.saveHabit(h); com.seventeenpi.core.common.LifeReminders.schedule(getApplication()) }
    fun archiveHabit(id: Long) = act("Habit removed (its history is kept)") { r.archiveHabit(id) }
    fun setHabitDone(id: Long, done: Boolean, day: Long = this.day.value) = act { r.setHabitDone(id, done, day) }
    // tasks
    fun saveTask(t: TaskEntity) = act("Task saved") { r.saveTask(t); com.seventeenpi.core.common.LifeReminders.schedule(getApplication()) }
    fun deleteTask(t: TaskEntity) = act("Task deleted") { r.deleteTask(t) }
    fun setTaskDone(t: TaskEntity, done: Boolean, day: Long = this.day.value) = act { r.setTaskDone(t, done, day) }
    // journal
    fun saveJournal(j: JournalEntity) = act("Journal saved") { r.saveJournal(j) }
    fun deleteJournal(id: Long) = act("Entry deleted") { r.deleteJournal(id) }
    // wellness
    fun addWater(d: Int) = act { r.addWater(d) }
    fun setSleep(min: Int?) = act("Sleep saved") { r.setSleep(min) }
    fun log(kind: ActivityKind, minutes: Int, label: String = "") = act(if (minutes > 0) "Saved ${minutes} min" else null) { c.growth.logActivity(kind, minutes, label) }
    // goals
    fun saveLifeGoal(g: LifeGoalEntity, firstSteps: List<String> = emptyList()) = act("Goal saved") {
        val id = r.saveLifeGoal(g); firstSteps.forEach { r.addMilestone(id, it) }
    }
    fun setLifeGoalDone(g: LifeGoalEntity, done: Boolean) = act(if (done) "Well done! Goal achieved." else null) { r.setLifeGoalDone(g, done) }
    fun deleteLifeGoal(id: Long) = act("Goal deleted") { r.deleteLifeGoal(id) }
    fun addMilestone(goalId: Long, title: String) = act { r.addMilestone(goalId, title) }
    fun setMilestoneDone(id: Long, done: Boolean) = act { r.setMilestoneDone(id, done) }
    fun deleteMilestone(id: Long) = act { r.deleteMilestone(id) }
    // money
    fun addExpense(paise: Long, category: String, note: String) = act("Expense added") { r.addExpense(paise, category, note) }
    fun deleteExpense(id: Long) = act { r.deleteExpense(id) }
    fun setBudget(category: String, limit: Long?) = act("Budget saved") { r.setBudget(category, limit) }
    fun addSavingGoal(title: String, target: Long) = act("Saving goal added") { r.addSavingGoal(title, target) }
    fun setSaved(id: Long, saved: Long) = act { r.setSaved(id, saved) }
    fun deleteSavingGoal(id: Long) = act { r.deleteSavingGoal(id) }
    // challenges
    fun joinChallenge(key: String) = act("Challenge started. One day at a time.") { r.joinChallenge(key) }
    fun endChallenge(id: Long) = act("Challenge ended") { r.endChallenge(id) }
    fun setChallengeDone(id: Long, done: Boolean) = act { r.setChallengeDone(id, done) }
    // prefs
    fun updatePrefs(f: (LifePrefs.Values) -> LifePrefs.Values) { c.lifePrefs.update(f); com.seventeenpi.core.common.LifeReminders.schedule(getApplication()) }

    // backup
    fun exportTo(uri: Uri) = act("Backup saved") {
        val json = r.exportJson()
        withContext(Dispatchers.IO) { getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } ?: error("Could not write the file") }
    }
    fun importFrom(uri: Uri) = viewModelScope.launch {
        runCatching {
            val text = withContext(Dispatchers.IO) { getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: error("Could not read the file") }
            r.importJson(text)
        }.onSuccess { say("Restored $it records from the backup") }.onFailure { say(it.message ?: "Could not restore") }
    }
}
