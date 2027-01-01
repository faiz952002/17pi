package com.seventeenpi.feature.growth.life

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import com.seventeenpi.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.data.db.ActivityKind
import com.seventeenpi.data.db.HabitEntity
import com.seventeenpi.data.db.JournalEntity
import com.seventeenpi.data.db.TaskEntity
import com.seventeenpi.engine.growth.Days
import com.seventeenpi.engine.growth.HabitStats
import com.seventeenpi.engine.growth.Months
import com.seventeenpi.engine.growth.Recurrence
import com.seventeenpi.engine.growth.TaskRules
import com.seventeenpi.engine.growth.Week
import com.seventeenpi.feature.growth.NeonPage
import com.seventeenpi.ui.components.GradientButton
import com.seventeenpi.ui.components.Neon
import kotlinx.coroutines.delay
import java.time.LocalDate

private val DAY_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")
private val HABIT_CATEGORIES = listOf("Health", "Mind", "Learning", "Fitness", "Productivity", "Character", "General")

// ───────────────────────── Habits ─────────────────────────

@Composable
fun HabitsScreen(d: LifeData, vm: LifeViewModel, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<HabitEntity?>(null) }
    var detail by remember { mutableStateOf<Long?>(null) }
    NeonPage("Habit Tracker", onBack) {
        MessageLine(vm)
        val (due, done) = d.habitsToday()
        Card(Neon.Green) {
            H("Today")
            Small(if (due == 0) "No habits planned for today." else "$done of $due done. Missing a day is okay; just continue tomorrow.")
            if (due > 0) Bar(100 * done / due)
        }
        val byCat = d.habits.groupBy { it.category }
        if (d.habits.isEmpty()) Card { Body("Start with one small habit, for example \"Drink a glass of water after waking up\" or \"Read 10 pages\".") }
        byCat.forEach { (cat, list) ->
            Small(cat.uppercase())
            list.forEach { h ->
                val checks = d.habitChecks[h.id] ?: emptySet()
                val scheduled = Days.isOn(h.mask, d.today)
                val streak = HabitStats.streak(d.today, h.createdDay, h.mask, checks)
                Card(if (h.reduce) Neon.Orange else Neon.Green, onClick = { detail = h.id }) {
                    if (scheduled) CheckRow(h.name, d.today in checks, sub = (if (h.reduce) "Stayed away today? " else "") + "Streak $streak", color = if (h.reduce) Neon.Orange else Neon.Green) { vm.setHabitDone(h.id, it) }
                    else { Body(h.name); Small("Not planned today · streak $streak") }
                    WeekDots(d.today, h, checks)
                }
            }
        }
        GradientButton("Add a habit") { editing = HabitEntity(0, "", "General", false, Days.EVERY_DAY, null, d.today, null) }
        Small("Good habits: tick when done. Habits to reduce: tick each day you stayed away. Removing a habit keeps its history.")
    }
    editing?.let { HabitDialog(it, onDismiss = { editing = null }) { h -> vm.saveHabit(h); editing = null } }
    detail?.let { id -> d.habits.firstOrNull { it.id == id }?.let { h -> HabitDetailDialog(d, h, vm, onEdit = { detail = null; editing = h }) { detail = null } } }
}

@Composable
private fun WeekDots(today: Long, h: HabitEntity, checks: Set<Long>) {
    val from = Week.start(today)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0..6) {
            val day = from + i
            val on = Days.isOn(h.mask, day)
            val c = when { !on -> com.seventeenpi.ui.components.Neon.Track; day in checks -> if (h.reduce) Neon.Orange else Neon.Green; day < today && day >= h.createdDay -> Neon.Rose.copy(alpha = 0.45f); else -> Neon.Muted.copy(alpha = 0.3f) }
            Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(c), contentAlignment = Alignment.Center) {
                Text(DAY_LETTERS[i], color = Color.White, fontSize = 11.sp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitDialog(start: HabitEntity, onDismiss: () -> Unit, onSave: (HabitEntity) -> Unit) {
    val ctx = LocalContext.current
    var h by remember { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (start.id == 0L) "New habit" else "Edit habit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(h.name, "Habit, e.g. Read 10 pages", { h = h.copy(name = it.take(50)) })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("Build a good habit", !h.reduce, Neon.Green) { h = h.copy(reduce = false) }
                    Pill("Reduce a habit", h.reduce, Neon.Orange) { h = h.copy(reduce = true) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HABIT_CATEGORIES.forEach { c -> Pill(c, h.category == c) { h = h.copy(category = c) } }
                }
                Small("Days")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DAY_LETTERS.forEachIndexed { i, l -> Pill(l, h.mask and (1 shl i) != 0) { h = h.copy(mask = h.mask xor (1 shl i)) } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("Every day", h.mask == Days.EVERY_DAY) { h = h.copy(mask = Days.EVERY_DAY) }
                    Pill("Weekdays", h.mask == Days.WEEKDAYS) { h = h.copy(mask = Days.WEEKDAYS) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextAction(h.reminderMin?.let { "Reminder ${hhmm(it)}" } ?: "Add a reminder") { pickTime(ctx, h.reminderMin ?: 8 * 60) { m -> h = h.copy(reminderMin = m) } }
                    if (h.reminderMin != null) TextAction("Remove", Neon.Muted) { h = h.copy(reminderMin = null) }
                }
            }
        },
        confirmButton = { TextButton(enabled = h.name.isNotBlank() && h.mask != 0, onClick = { onSave(h) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun HabitDetailDialog(d: LifeData, h: HabitEntity, vm: LifeViewModel, onEdit: () -> Unit, onDismiss: () -> Unit) {
    val checks = d.habitChecks[h.id] ?: emptySet()
    val week = HabitStats.range(Week.start(d.today), d.today, d.today, h.createdDay, h.mask, checks)
    val month = HabitStats.range(Months.start(d.today), d.today, d.today, h.createdDay, h.mask, checks)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(h.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Current streak: ${HabitStats.streak(d.today, h.createdDay, h.mask, checks)} · Best: ${HabitStats.best(d.today, h.createdDay, h.mask, checks)}")
                Text("This week: ${week.percent?.let { "$it%" } ?: "—"} (${week.done}/${week.scheduled})")
                Text("This month: ${month.percent?.let { "$it%" } ?: "—"} (${month.done}/${month.scheduled}) · missed ${month.missed.size}")
                MonthCalendar(d.today, h, checks) { day, on -> vm.setHabitDone(h.id, on, day) }
                Text("Tap a past day to correct it.", fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = {
            Row {
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = { vm.archiveHabit(h.id); onDismiss() }) { Text("Remove") }
            }
        },
    )
}

/** This month as a calendar; tap a scheduled past day or today to toggle it. */
@Composable
private fun MonthCalendar(today: Long, h: HabitEntity, checks: Set<Long>, onToggle: (Long, Boolean) -> Unit) {
    val first = Months.start(today); val last = Months.end(today)
    val lead = Days.weekday(first) - 1
    val cells = List(lead) { null as Long? } + (first..last).toList()
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (i in 0 until 7) {
                    val day = week.getOrNull(i)
                    val bg = when {
                        day == null -> Color.Transparent
                        !Days.isOn(h.mask, day) || day < h.createdDay -> Color(0xFF2A2F55)
                        day in checks -> if (h.reduce) Neon.Orange else Neon.Green
                        day < today -> Neon.Rose.copy(alpha = 0.4f)
                        else -> Color(0xFF3A3F70)
                    }
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(4.dp)).background(bg)
                            .then(if (day != null && day <= today && day >= h.createdDay && Days.isOn(h.mask, day)) Modifier.clickableNoRipple { onToggle(day, day !in checks) } else Modifier),
                        contentAlignment = Alignment.Center,
                    ) { if (day != null) Text(LocalDate.ofEpochDay(day).dayOfMonth.toString(), fontSize = 10.sp, color = Color.White) }
                }
            }
        }
    }
}

internal fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

// ───────────────────────── Productivity ─────────────────────────

@Composable
fun ProductivityHubScreen(d: LifeData, vm: LifeViewModel, onBack: () -> Unit, onFocus: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<TaskEntity?>(null) }
    val ctx0 = LocalContext.current
    LaunchedEffect(Unit) { settleStrict(ctx0, vm) }
    NeonPage("Productivity", onBack) {
        MessageLine(vm)
        Tabs(listOf("Today", "Week", "Month", "Pomodoro", "Strict focus", "Rooms", "Report"), tab, Neon.Orange) { tab = it }
        when (tab) {
            0 -> DayTasks(d, d.today, vm) { editing = it }
            1 -> { for (day in d.today..d.today + 6) { Small(dayLabel(day, d.today).uppercase()); DayTasks(d, day, vm, compact = true) { editing = it } } }
            2 -> MonthPlanner(d, vm) { editing = it }
            3 -> Pomodoro(vm, onFocus)
            4 -> StrictFocus(d, vm)
            5 -> FocusRooms()
            else -> ProductivityReport(d)
        }
        if (tab < 3) GradientButton("Add a task") { editing = TaskEntity(0, "", 0, d.today, if (tab == 0) d.today else null, null, Recurrence.NONE.name, false, 0, false) }
    }
    editing?.let { TaskDialog(it, d.today, onDismiss = { editing = null }, onDelete = { t -> vm.deleteTask(t); editing = null }) { t -> vm.saveTask(t); editing = null } }
}

@Composable
private fun DayTasks(d: LifeData, day: Long, vm: LifeViewModel, compact: Boolean = false, onEdit: (TaskEntity) -> Unit) {
    val list = d.tasksFor(day)
    Card(Neon.Orange) {
        if (list.isEmpty()) Small(if (day == d.today) "Nothing planned. Add your top task for today." else "Nothing planned.")
        list.forEach { t ->
            val rec = runCatching { Recurrence.valueOf(t.recurrence) }.getOrDefault(Recurrence.NONE)
            val overdue = day == d.today && TaskRules.isOverdue(d.today, rec, t.dueDay, t.doneOneOff)
            val sub = listOfNotNull(
                when (t.priority) { 2 -> "Top priority"; 1 -> "High"; else -> null },
                t.dueMin?.let { hhmm(it) }, if (rec != Recurrence.NONE) rec.name.lowercase().replaceFirstChar { it.uppercase() } else null,
                if (overdue) "overdue since ${dayLabel(t.dueDay!!, d.today)}" else null,
            ).joinToString(" · ").ifEmpty { null }
            CheckRow(t.title, d.isTaskDone(t, day), sub, Neon.Orange, trailing = { TextAction("Edit", Neon.Muted) { onEdit(t) } }) { vm.setTaskDone(t, it, day) }
        }
        if (!compact && list.isNotEmpty()) Small("${list.count { d.isTaskDone(it, day) }} of ${list.size} done")
    }
}

@Composable
private fun MonthPlanner(d: LifeData, vm: LifeViewModel, onEdit: (TaskEntity) -> Unit) {
    var sel by remember { mutableLongStateOf(d.today) }
    val first = Months.start(d.today); val last = Months.end(d.today)
    Card(Neon.Orange) {
        H(LocalDate.ofEpochDay(d.today).month.name.lowercase().replaceFirstChar { it.uppercase() })
        val cells = List(Days.weekday(first) - 1) { null as Long? } + (first..last).toList()
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (i in 0 until 7) {
                    val day = week.getOrNull(i)
                    val n = day?.let { d.tasksFor(it).size } ?: 0
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(6.dp))
                            .background(when { day == null -> Color.Transparent; day == sel -> Neon.Orange; n > 0 -> Neon.Orange.copy(alpha = 0.3f); else -> com.seventeenpi.ui.components.Neon.Track })
                            .then(if (day != null) Modifier.clickableNoRipple { sel = day } else Modifier),
                        contentAlignment = Alignment.Center,
                    ) { if (day != null) Text("${LocalDate.ofEpochDay(day).dayOfMonth}", color = Color.White, fontSize = 11.sp) }
                }
            }
        }
    }
    Small(dayLabel(sel, d.today).uppercase())
    DayTasks(d, sel, vm, onEdit = onEdit)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskDialog(start: TaskEntity, today: Long, onDismiss: () -> Unit, onDelete: (TaskEntity) -> Unit, onSave: (TaskEntity) -> Unit) {
    val ctx = LocalContext.current
    var t by remember { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (start.id == 0L) "New task" else "Edit task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(t.title, "Task", { t = t.copy(title = it.take(120)) })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Normal", "High", "Top").forEachIndexed { i, p -> Pill(p, t.priority == i, Neon.Orange) { t = t.copy(priority = i) } }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextAction(t.dueDay?.let { dayLabel(it, today) } ?: "No date") { pickDate(ctx, t.dueDay ?: today) { day -> t = t.copy(dueDay = day, startDay = day) } }
                    TextAction(t.dueMin?.let { "At ${hhmm(it)} (reminder)" } ?: "No time") { pickTime(ctx, t.dueMin ?: 9 * 60) { m -> t = t.copy(dueMin = m) } }
                    if (t.dueMin != null) TextAction("×", Neon.Muted) { t = t.copy(dueMin = null) }
                }
                Small("Repeat")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(Recurrence.NONE to "Once", Recurrence.DAILY to "Daily", Recurrence.WEEKDAYS to "Mon–Fri", Recurrence.WEEKLY to "Weekly", Recurrence.MONTHLY to "Monthly").forEach { (r, l) ->
                        Pill(l, t.recurrence == r.name, Neon.Orange) { t = t.copy(recurrence = r.name, startDay = t.dueDay ?: today) }
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = t.title.isNotBlank(), onClick = { onSave(t) }) { Text("Save") } },
        dismissButton = {
            Row {
                if (start.id != 0L) TextButton(onClick = { onDelete(start) }) { Text("Delete") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/** Pomodoro: 25 minutes focus, 5 break (or 50/10). Focus minutes are logged; distractions are counted (a number only). */
@Composable
private fun Pomodoro(vm: LifeViewModel, onFocus: () -> Unit) {
    val ctx = LocalContext.current
    val focus = remember { com.seventeenpi.core.common.FocusMode.load(ctx) }
    var pauseApps by rememberSaveable { mutableStateOf(focus.duringPomodoro) }
    var chooseApps by remember { mutableStateOf(false) }
    var length by rememberSaveable { mutableIntStateOf(25) }
    var startedAt by rememberSaveable { mutableLongStateOf(0L) }
    var onBreak by rememberSaveable { mutableStateOf(false) }
    var rounds by rememberSaveable { mutableIntStateOf(0) }
    var distractions by rememberSaveable { mutableIntStateOf(0) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val running = startedAt > 0
    val total = (if (onBreak) (if (length == 25) 5 else 10) else length) * 60L
    LaunchedEffect(running) { while (running) { now = System.currentTimeMillis(); delay(500) } }
    val left = if (running) (total - (now - startedAt) / 1000).coerceAtLeast(0) else total
    fun saveFocus() {
        if (startedAt > 0 && !onBreak) vm.log(ActivityKind.FOCUS, ((System.currentTimeMillis() - startedAt) / 60_000).toInt(), if (distractions > 0) "Pomodoro · $distractions distractions" else "Pomodoro")
    }
    fun focusApps(on: Boolean) {
        if (on && pauseApps) com.seventeenpi.core.common.FocusMode.start(ctx, length, "focus time") else com.seventeenpi.core.common.FocusMode.stop(ctx)
    }
    DisposableEffect(Unit) { onDispose { saveFocus(); if (startedAt > 0) com.seventeenpi.core.common.FocusMode.stop(ctx) } }
    if (running && left == 0L) LaunchedEffect(startedAt) {
        saveFocus()
        if (!onBreak) rounds++
        onBreak = !onBreak; distractions = 0
        startedAt = System.currentTimeMillis()
        focusApps(!onBreak)
    }
    Card(Neon.Orange) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("25 / 5", length == 25, Neon.Orange) { if (!running) length = 25 }
            Pill("50 / 10 deep work", length == 50, Neon.Orange) { if (!running) length = 50 }
        }
        Text(if (onBreak) "Break" else "Focus", color = Neon.Muted)
        Text("%02d:%02d".format(left / 60, left % 60), color = if (onBreak) Neon.Green else Neon.Orange, fontSize = 52.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GradientButton(if (running) "Stop and save" else "Start") {
                if (running) { saveFocus(); startedAt = 0; onBreak = false; focusApps(false) } else { startedAt = System.currentTimeMillis(); now = startedAt; focusApps(true) }
            }
            if (running && !onBreak) TextAction("I got distracted (+1)", Neon.Rose) { distractions++ }
        }
        Small("Rounds this session: $rounds · distractions this round: $distractions. Focus minutes are saved when a round ends or you stop.")
        FocusSoundPicker(Neon.Orange)
        Tick("Pause distracting apps during focus", pauseApps) { pauseApps = it; com.seventeenpi.core.common.FocusMode.setDuringPomodoro(ctx, it) }
        if (pauseApps) Row { TextAction("Choose apps (${com.seventeenpi.core.common.FocusMode.state.value.apps.size})") { chooseApps = true } }
        if (pauseApps) Small("Needs the 17π blocker on in Accessibility settings (Protection → Apps, Shorts and Reels). Phone and Settings always work.")
    }
    if (chooseApps) FocusAppsDialog { chooseApps = false }
    Card { Body("Want a simple timer with your week chart?"); TextAction("Open the focus timer", onClick = onFocus) }
}

@Composable
private fun ProductivityReport(d: LifeData) {
    val from = Week.start(d.today)
    val focus = d.minutesByDay(setOf(ActivityKind.FOCUS), from, d.today)
    LevelCard(d.today)
    Card(Neon.Orange) {
        H("Today")
        val ts = d.tasksFor(d.today)
        Row { Stat("${ts.count { d.isTaskDone(it, d.today) }}/${ts.size}", "tasks done", modifier = Modifier.weight(1f)); Stat("${focus[d.today] ?: 0}m", "focus", modifier = Modifier.weight(1f)) }
        val distractions = d.activities.filter { it.day == d.today && it.kind == ActivityKind.FOCUS.name }.sumOf { Regex("(\\d+) distractions").find(it.label)?.groupValues?.get(1)?.toInt() ?: 0 }
        Small("Distractions noted today: $distractions")
    }
    Card(Neon.Orange) {
        H("This week · tasks completed")
        Bars((0..6).map { shortDay(from + it) to (d.doneByDay[from + it] ?: 0) }, Neon.Orange)
        H("This week · focus minutes")
        Bars((0..6).map { shortDay(from + it) to (focus[from + it] ?: 0) }, Neon.Cyan)
    }
    Card {
        H("Completed recently")
        val recent = d.tasks.flatMap { t -> (d.taskDone[t.id] ?: emptySet()).map { day -> day to t.title } }.sortedByDescending { it.first }.take(15)
        if (recent.isEmpty()) Small("Nothing completed yet.")
        recent.forEach { (day, title) -> Small("${dayLabel(day, d.today)} · $title", Neon.Text) }
    }
}

// ───────────────────────── Journal ─────────────────────────

private val MOODS = listOf("😞" to "Very low", "🙁" to "Low", "😐" to "Okay", "🙂" to "Good", "😄" to "Very good")

@Composable
fun JournalScreen(d: LifeData, vm: LifeViewModel, onBack: () -> Unit, startDay: Long? = null) {
    var day by rememberSaveable { mutableLongStateOf(startDay ?: d.today) }
    var query by rememberSaveable { mutableStateOf("") }
    val existing = d.journal.firstOrNull { it.day == day }
    LockedJournal(d.prefs.lockJournal, onBack) { NeonPage("Daily Journal", onBack) {
        MessageLine(vm)
        Small("Private: saved only on this phone, never sent anywhere.")
        JournalForm(day, d.today, existing, vm, onPickDay = { day = it })
        H("Past entries")
        Field(query, "Search your journal", { query = it })
        val list = d.journal.filter { j -> query.isBlank() || listOf(j.learned, j.achieved, j.improve, j.grateful, j.tomorrow, j.notes).any { it.contains(query, true) } }
        if (list.isEmpty()) Small(if (query.isBlank()) "No entries yet." else "Nothing found.")
        list.take(60).forEach { j ->
            Card(onClick = { day = j.day }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Body(dayLabel(j.day, d.today) + (j.mood?.let { "  " + MOODS[it - 1].first } ?: ""))
                }
                val preview = listOf(j.achieved, j.learned, j.grateful, j.notes).firstOrNull { it.isNotBlank() }.orEmpty()
                if (preview.isNotBlank()) Small(preview.take(120))
                Row { TextAction("Open") { day = j.day }; TextAction("Delete", Neon.Rose) { vm.deleteJournal(j.id) } }
            }
        }
    } }
}

@Composable
private fun JournalForm(day: Long, today: Long, existing: JournalEntity?, vm: LifeViewModel, onPickDay: (Long) -> Unit) {
    val ctx = LocalContext.current
    var learned by remember(day, existing?.updatedAt) { mutableStateOf(existing?.learned.orEmpty()) }
    var achieved by remember(day, existing?.updatedAt) { mutableStateOf(existing?.achieved.orEmpty()) }
    var improve by remember(day, existing?.updatedAt) { mutableStateOf(existing?.improve.orEmpty()) }
    var grateful by remember(day, existing?.updatedAt) { mutableStateOf(existing?.grateful.orEmpty()) }
    var tomorrow by remember(day, existing?.updatedAt) { mutableStateOf(existing?.tomorrow.orEmpty()) }
    var notes by remember(day, existing?.updatedAt) { mutableStateOf(existing?.notes.orEmpty()) }
    var mood by remember(day, existing?.updatedAt) { mutableStateOf(existing?.mood) }
    Card(Neon.Pink) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            H(dayLabel(day, today)); TextAction("Change day") { pickDate(ctx, day) { if (it <= today) onPickDay(it) } }
        }
        Small("Mood and feelings")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { MOODS.forEachIndexed { i, (e, _) -> Pill(e, mood == i + 1, Neon.Pink) { mood = if (mood == i + 1) null else i + 1 } } }
        mood?.let { Small(MOODS[it - 1].second) }
        Field(learned, "What did I learn today?", { learned = it }, single = false)
        Field(achieved, "What did I achieve today?", { achieved = it }, single = false)
        Field(improve, "What could I improve?", { improve = it }, single = false)
        Field(grateful, "What am I grateful for?", { grateful = it }, single = false)
        Field(tomorrow, "My biggest priority tomorrow", { tomorrow = it })
        Field(notes, "Personal notes", { notes = it }, single = false)
        GradientButton("Save") { vm.saveJournal(JournalEntity(existing?.id ?: 0, day, learned, achieved, improve, grateful, tomorrow, mood, notes, 0)) }
    }
}

/** Shared by Mind (mood tracker) and Analytics. */
internal fun moodLabel(m: Int) = MOODS[(m - 1).coerceIn(0, 4)].first

/** Pick the apps that focus mode pauses (launchable apps on this phone). */
@Composable
internal fun FocusAppsDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var chosen by remember { mutableStateOf(com.seventeenpi.core.common.FocusMode.load(ctx).apps) }
    LaunchedEffect(Unit) {
        apps = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val pm = ctx.packageManager
            pm.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }.distinctBy { it.first }
                .filter { com.seventeenpi.engine.AppBlockRules.canBlock(it.first, ctx.packageName) }
                .sortedWith(compareBy({ it.first !in chosen }, { it.second.lowercase() }))
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Apps to pause during focus") },
        text = {
            Column(Modifier.androidx_verticalScroll()) {
                if (apps.isEmpty()) Text("Loading…")
                apps.forEach { (pkg, label) -> Tick(label, pkg in chosen) { on -> chosen = if (on) chosen + pkg else chosen - pkg } }
            }
        },
        confirmButton = { TextButton(onClick = { com.seventeenpi.core.common.FocusMode.setApps(ctx, chosen); onDismiss() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Modifier.androidx_verticalScroll(): Modifier = this.heightIn(max = 420.dp).verticalScroll(rememberScrollState())
