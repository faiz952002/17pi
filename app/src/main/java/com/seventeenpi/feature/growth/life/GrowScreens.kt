package com.seventeenpi.feature.growth.life

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import com.seventeenpi.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.seventeenpi.data.db.ActivityKind
import com.seventeenpi.data.db.LifeGoalEntity
import com.seventeenpi.engine.growth.Challenges
import com.seventeenpi.engine.growth.HabitStats
import com.seventeenpi.engine.growth.LifeContent
import com.seventeenpi.engine.growth.Months
import com.seventeenpi.engine.growth.Week
import com.seventeenpi.feature.growth.NeonPage
import com.seventeenpi.ui.components.GradientButton
import com.seventeenpi.ui.components.Neon

@Composable
fun LessonScreen(key: String, onBack: () -> Unit) {
    val l = LifeContent.lessons.firstOrNull { it.key == key }
    NeonPage(l?.title ?: "Lesson", onBack) {
        if (l == null) { Body("This lesson was not found."); return@NeonPage }
        Card(Neon.Purple) { l.points.forEachIndexed { i, p -> Body("${i + 1}. $p") } }
        Card(Neon.Gold) { H("Try this"); Body(l.practice) }
        if (l.area == "Money") Small("Education only, not financial advice.")
    }
}

// ───────────────────────── Knowledge & Learning ─────────────────────────

@Composable
fun LearningHubScreen(d: LifeData, vm: LifeViewModel, onBack: () -> Unit, onCourses: () -> Unit, onSkills: () -> Unit, onLesson: (String) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    NeonPage("Knowledge & Learning", onBack) {
        MessageLine(vm)
        val from = Week.start(d.today)
        val mins = d.minutes(ActivityKind.LEARNING, from, d.today) + d.minutes(ActivityKind.READING, from, d.today)
        Card(Neon.Blue) {
            H("This week: ${mins} min learning")
            val target = d.prefs.learningTarget
            if (target > 0) { val today = d.minutes(ActivityKind.LEARNING, d.today, d.today) + d.minutes(ActivityKind.READING, d.today, d.today); Small("Today ${today} of $target min (your daily goal)"); Bar((100 * today / target).toInt(), Neon.Blue) }
            Small("Learning streak: ${learningStreak(d)} days")
        }
        Card(Neon.Blue, onClick = onCourses) { H("Courses: learn new skills"); Small("20 courses with chapters, quizzes, a final exam and a certificate. Beginner to advanced.") }
        Card(Neon.Cyan, onClick = onSkills) { H("Learning timer"); Small("Time a session for any skill you choose.") }
        Tabs(listOf("Reading", "Words", "Quiz", "Thinking", "Books"), tab, Neon.Blue) { tab = it }
        when (tab) {
            0 -> Reading(d, vm)
            1 -> Vocabulary(d)
            2 -> DailyQuiz(d)
            3 -> listOf("critical", "problem", "decide").forEach { k -> LifeContent.lessons.first { it.key == k }.let { l -> Card(Neon.Blue, onClick = { onLesson(l.key) }) { H(l.title); Small(l.points.first()) } } }
            else -> LifeContent.keyIdeas.forEach { b -> Card(Neon.Blue) { H(b.book); Small(b.author + " · public domain"); b.ideas.forEach { Body("• $it") } } }
        }
    }
}

private fun learningStreak(d: LifeData): Int {
    val days = d.activities.filter { it.kind == ActivityKind.LEARNING.name || it.kind == ActivityKind.READING.name }.map { it.day }.toSet()
    return HabitStats.streak(d.today, d.today - 365, com.seventeenpi.engine.growth.Days.EVERY_DAY, days)
}

@Composable
private fun Reading(d: LifeData, vm: LifeViewModel) {
    var book by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("") }
    var pages by remember { mutableStateOf("") }
    Card(Neon.Blue) {
        H("Reading tracker")
        Field(book, "Book", { book = it.take(60) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(minutes, "Minutes", { minutes = it.filter(Char::isDigit).take(3) }, modifier = Modifier.weight(1f))
            Field(pages, "Pages (optional)", { pages = it.filter(Char::isDigit).take(4) }, modifier = Modifier.weight(1f))
        }
        GradientButton("Save reading") {
            val m = minutes.toIntOrNull()
            if (book.isBlank() || m == null || m <= 0) vm.say("Add the book and minutes") else { vm.log(ActivityKind.READING, m, book.trim() + (pages.toIntOrNull()?.let { " · $it pages" } ?: "")); minutes = ""; pages = "" }
        }
    }
    val books = d.activities.filter { it.kind == ActivityKind.READING.name }.groupBy { it.label.substringBefore(" · ") }
    if (books.isNotEmpty()) Card {
        H("Your books")
        books.forEach { (b, rows) ->
            val p = rows.sumOf { Regex("(\\d+) pages").find(it.label)?.groupValues?.get(1)?.toInt() ?: 0 }
            Body("$b · ${rows.sumOf { it.minutes }} min" + if (p > 0) " · $p pages" else "")
        }
    }
}

@Composable
private fun Vocabulary(d: LifeData) {
    Card(Neon.Blue) {
        H("Today's 5 words")
        LifeContent.daily(LifeContent.words, d.today, 5).forEach { w ->
            Body(w.word); Small("${w.meaning} · ${w.hindi}"); Small("\"${w.example}\"", Neon.Text)
        }
        Small("New words every day. Test yourself in Quiz.")
    }
}

@Composable
private fun DailyQuiz(d: LifeData) {
    val answers = remember(d.today) { mutableStateMapOf<Int, Int>() }
    val facts = remember(d.today) { LifeContent.daily(LifeContent.facts, d.today, 5) }
    Card(Neon.Blue) {
        H("Daily quiz")
        Small("Vocabulary")
        for (i in 0 until 5) {
            val (w, opts) = LifeContent.wordQuiz(d.today, i)
            Body("${i + 1}. \"${w.word}\" means…")
            QuizOptions(opts, opts.indexOf(w.meaning), answers[i]) { answers[i] = it }
        }
        Small("General knowledge")
        facts.forEachIndexed { j, f ->
            val i = 5 + j
            Body("${i + 1}. ${f.question}")
            QuizOptions(f.options, f.answer, answers[i]) { answers[i] = it }
            if (answers[i] != null) Small(f.note)
        }
        if (answers.size == 10) {
            val right = (0 until 5).count { val (w, o) = LifeContent.wordQuiz(d.today, it); answers[it] == o.indexOf(w.meaning) } + facts.indices.count { answers[5 + it] == facts[it].answer }
            H("Score: $right / 10")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuizOptions(options: List<String>, right: Int, picked: Int?, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { k, o ->
            val color = when { picked == null -> Neon.Blue; k == right -> Neon.Green; k == picked -> Neon.Rose; else -> Neon.Muted }
            Pill(o, picked != null && (k == right || k == picked), color) { if (picked == null) onPick(k) }
        }
    }
}

// ───────────────────────── Career & Skills ─────────────────────────

@Composable
fun CareerScreen(d: LifeData, vm: LifeViewModel, onBack: () -> Unit, onLesson: (String) -> Unit, onCourses: () -> Unit) {
    NeonPage("Career & Skills", onBack) {
        MessageLine(vm)
        val current = d.lifeGoals.filter { it.area == "Career" && it.doneDay == null }
        Card(Neon.Blue) {
            H("My career goal")
            if (current.isEmpty()) Small("Choose a path below: 17π adds it to Life Goals with a step-by-step roadmap you can tick off and change.")
            current.forEach { g ->
                val steps = d.milestones.filter { it.goalId == g.id }
                Body(g.title)
                if (steps.isNotEmpty()) { val p = 100 * steps.count { it.doneDay != null } / steps.size; Bar(p, Neon.Blue); Small("$p% of roadmap done") }
                steps.forEach { m -> CheckRow(m.title, m.doneDay != null, color = Neon.Blue) { vm.setMilestoneDone(m.id, it) } }
            }
        }
        Small("CAREER ROADMAPS")
        LifeContent.careers.forEach { c ->
            val taken = current.any { it.title == "Become: ${c.title}" }
            Card(Neon.Blue) {
                H(c.title); Small(c.steps.take(3).joinToString(" → ") + " → …")
                if (!taken) TextAction("Choose this goal") {
                    vm.saveLifeGoal(LifeGoalEntity(0, "Become: ${c.title}", "Career", "LONG", "", null, d.today, null), c.steps)
                    vm.updatePrefs { it.copy(careerGoal = c.title) }
                } else Small("Your current goal", Neon.Green)
            }
        }
        Small("SKILLS")
        LifeContent.lessons.filter { it.area == "Career" }.forEach { l -> Card(Neon.Cyan, onClick = { onLesson(l.key) }) { H(l.title); Small(l.points.first()) } }
        Card(Neon.Purple, onClick = onCourses) { H("Digital, computer and programming skills"); Small("Open the courses library.") }
    }
}

// ───────────────────────── Relationships & Character ─────────────────────────

@Composable
fun PeopleScreen(character: Boolean, d: LifeData, vm: LifeViewModel, onBack: () -> Unit, onLesson: (String) -> Unit, onJournal: () -> Unit, onChallenges: () -> Unit) {
    val area = if (character) "Character" else "Relationships"
    var reflection by remember { mutableStateOf("") }
    NeonPage(if (character) "Character Development" else "Relationships", onBack) {
        MessageLine(vm)
        Card(Neon.Pink) {
            H(if (character) "Today's reflection" else "Today's kindness")
            if (character) {
                val prompt = LifeContent.daily(LifeContent.reflectionPrompts, d.today, 1).first()
                Body(prompt)
                Field(reflection, "My answer (saved in today's journal)", { reflection = it }, single = false)
                TextAction("Save to journal") {
                    if (reflection.isNotBlank()) {
                        val j = d.journal.firstOrNull { it.day == d.today } ?: com.seventeenpi.data.db.JournalEntity(0, d.today, "", "", "", "", "", null, "", 0)
                        vm.saveJournal(j.copy(notes = (j.notes + "\n$prompt\n$reflection").trim())); reflection = ""
                    }
                }
            } else {
                LifeContent.daily(LifeContent.kindness, d.today, 3).forEach { Body("• $it") }
                Small("Pick one. Small acts matter.")
            }
        }
        LifeContent.lessons.filter { it.area == area }.forEach { l -> Card(Neon.Pink, onClick = { onLesson(l.key) }) { H(l.title); Small(l.points.first()) } }
        Card(Neon.Gold, onClick = onChallenges) { H(if (character) "30-day kindness challenge" else "Gratitude challenge"); Small("Build it one day at a time in Challenges.") }
        Card(Neon.Purple, onClick = onJournal) { H("Gratitude journal"); Small("Write who and what you are thankful for.") }
        Small("Becoming a better person matters as much as being productive.")
    }
}

// ───────────────────────── Challenges & Achievements ─────────────────────────

@Composable
fun ChallengesScreen(d: LifeData, vm: LifeViewModel, onBack: () -> Unit) {
    NeonPage("Challenges & Achievements", onBack) {
        MessageLine(vm)
        val active = d.joins.filter { it.endedDay == null }
        if (active.isNotEmpty()) Small("ACTIVE")
        active.forEach { j ->
            val c = Challenges.byKey(j.challengeKey) ?: return@forEach
            val checks = d.challengeChecks[j.id] ?: emptySet()
            val p = Challenges.progress(c, j.startDay, d.today, checks)
            Card(Neon.Gold) {
                H(c.title); Small("Daily: ${c.daily}")
                CheckRow("Done today", d.today in checks, color = Neon.Gold) { vm.setChallengeDone(j.id, it) }
                Bar(100 * p.run / c.days, Neon.Gold)
                Small(if (p.completed) "Completed! 🏅" else "Day ${p.run} of ${c.days} in a row · ${p.totalChecked} days done in total. A missed day just starts a new run.")
                TextAction(if (p.completed) "Finish" else "Stop this challenge", Neon.Muted) { vm.endChallenge(j.id) }
            }
        }
        Small("START A CHALLENGE")
        Challenges.all.filter { c -> active.none { it.challengeKey == c.key } }.forEach { c ->
            Card(Neon.Orange) { H(c.title); Small("${c.days} days · ${c.area} · ${c.daily}"); TextAction("Start") { vm.joinChallenge(c.key) } }
        }
        Small("ACHIEVEMENTS")
        Card(Neon.Gold) {
            val badges = achievements(d)
            if (badges.isEmpty()) Small("Your badges appear here as you go. No pressure — they are just for you.")
            badges.forEach { Body(it) }
        }
    }
}

/** Badges from recorded activity only. */
internal fun achievements(d: LifeData): List<String> = buildList {
    val completed = d.joins.count { j -> Challenges.byKey(j.challengeKey)?.let { c -> Challenges.progress(c, j.startDay, d.today, d.challengeChecks[j.id] ?: emptySet()).completed } == true }
    if (completed > 0) add("🏅 Completed $completed challenge${if (completed > 1) "s" else ""}")
    val best = d.habits.maxOfOrNull { HabitStats.best(d.today, it.createdDay, it.mask, d.habitChecks[it.id] ?: emptySet()) } ?: 0
    listOf(100, 30, 21, 7).firstOrNull { best >= it }?.let { add("🔥 $it-day habit streak") }
    if (d.journal.size >= 30) add("📓 30 journal entries") else if (d.journal.size >= 7) add("📓 7 journal entries") else if (d.journal.isNotEmpty()) add("📓 First journal entry")
    val goals = d.lifeGoals.count { it.doneDay != null }
    if (goals > 0) add("🏆 $goals goal${if (goals > 1) "s" else ""} achieved")
    val focus = d.activities.filter { it.kind == ActivityKind.FOCUS.name }.sumOf { it.minutes }
    listOf(6000, 1500, 600, 60).firstOrNull { focus >= it }?.let { add("🎯 ${it / 60} hours of focus") }
    val workouts = d.activities.count { it.kind == ActivityKind.WORKOUT.name }
    listOf(50, 20, 5, 1).firstOrNull { workouts >= it }?.let { add("💪 $it workout${if (it > 1) "s" else ""}") }
    val tasks = d.doneByDay.values.sum()
    listOf(500, 100, 25, 1).firstOrNull { tasks >= it }?.let { add("✅ $it task${if (it > 1) "s" else ""} completed") }
}

// ───────────────────────── Analytics ─────────────────────────

@Composable
fun AnalyticsScreen(d: LifeData, goalPercent: Int?, onBack: () -> Unit) {
    var month by rememberSaveable { mutableStateOf(false) }
    NeonPage("Personal Analytics", onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Pill("This week", !month, Neon.Cyan) { month = false }; Pill("This month", month, Neon.Cyan) { month = true } }
        val from = if (month) Months.start(d.today) else Week.start(d.today)
        val days = (from..d.today).toList()
        val prevFrom = if (month) Months.start(from - 1) else from - 7
        val prevTo = from - 1
        fun lab(day: Long) = if (month) java.time.LocalDate.ofEpochDay(day).dayOfMonth.toString() else shortDay(day)
        val score = d.growthScore(if (month) null else goalPercent, from, d.today)
        val prevScore = d.growthScore(null, prevFrom, prevTo)
        Card(Neon.Cyan) {
            H("Growth score: ${score ?: "—"}")
            Small(if (score == null) "Set up habits or daily targets to see a score." else "Based on your habits, goals and time against your own daily targets." + (prevScore?.let { " Previous period: $it." } ?: ""))
        }
        Card(Neon.Green) {
            H("Habits")
            val pct = d.habitWeekPercent(from, d.today)
            Small(pct?.let { "$it% of planned habit days done" } ?: "No habits yet.")
            Bars(days.map { day -> lab(day) to d.habits.count { day in (d.habitChecks[it.id] ?: emptySet()) } }, Neon.Green)
        }
        mapOf(
            "Focus minutes" to (setOf(ActivityKind.FOCUS) to Neon.Orange),
            "Learning minutes" to (setOf(ActivityKind.LEARNING, ActivityKind.READING) to Neon.Blue),
            "Mindfulness minutes" to (setOf(ActivityKind.BREATHING, ActivityKind.MEDITATION) to Neon.Green),
            "Fitness minutes" to (setOf(ActivityKind.WORKOUT) to Neon.Rose),
        ).forEach { (title, kc) ->
            val (kinds, color) = kc
            val per = d.minutesByDay(kinds, from, d.today)
            val now = per.values.sum(); val before = d.minutesByDay(kinds, prevFrom, prevTo).values.sum()
            Card(color) {
                H("$title: $now")
                Small(when { before == 0 -> "Nothing in the previous period to compare."; now >= before -> "Up from $before in the previous period."; else -> "Down from $before in the previous period — a gentle nudge to make time for it." })
                Bars(days.map { lab(it) to (per[it] ?: 0) }, color)
            }
        }
        Card(Neon.Orange) {
            H("Tasks completed: ${days.sumOf { d.doneByDay[it] ?: 0 }}")
            Bars(days.map { lab(it) to (d.doneByDay[it] ?: 0) }, Neon.Orange)
        }
        Card(Neon.Violet) {
            val doneGoals = d.lifeGoals.count { it.doneDay != null && it.doneDay >= from }
            H("Goals achieved: $doneGoals")
            val steps = d.milestones.count { it.doneDay != null && it.doneDay >= from }
            Small("$steps goal steps completed in this period.")
        }
        Card(Neon.Pink) {
            val moods = d.journal.filter { it.day >= from && it.mood != null }.sortedBy { it.day }
            H("Mood")
            Small(if (moods.isEmpty()) "Record your mood in the journal to see it here." else moods.joinToString(" ") { moodLabel(it.mood!!) })
        }
        Card {
            H("Insights")
            insights(d, from).forEach { Body("• $it") }
        }
    }
}

private fun insights(d: LifeData, from: Long): List<String> = buildList {
    val habits = d.habits.map { h -> h to HabitStats.range(from, d.today, d.today, h.createdDay, h.mask, d.habitChecks[h.id] ?: emptySet()) }.filter { it.second.scheduled > 0 }
    habits.maxByOrNull { it.second.percent ?: 0 }?.let { (h, r) -> if ((r.percent ?: 0) >= 70) add("You are consistent with \"${h.name}\" (${r.percent}%).") }
    habits.minByOrNull { it.second.percent ?: 100 }?.let { (h, r) -> if ((r.percent ?: 100) < 50) add("\"${h.name}\" needs more consistency (${r.percent}%). Try a smaller version or a reminder.") }
    val byWeekday = d.activities.filter { it.kind == ActivityKind.FOCUS.name && it.day >= d.today - 56 }.groupBy { com.seventeenpi.engine.growth.Days.weekday(it.day) }.mapValues { it.value.sumOf { a -> a.minutes } }
    byWeekday.maxByOrNull { it.value }?.let { add("Your best focus day is usually ${java.time.DayOfWeek.of(it.key).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())}.") }
    if (d.journal.none { it.day >= from }) add("No journal entries this period. Two minutes at night can help you notice progress.")
    if (isEmpty()) add("Keep recording your days; insights appear once there is enough to compare.")
}

// ───────────────────────── Settings ─────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LifeSettingsScreen(d: LifeData, vm: LifeViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = d.prefs
    var name by remember(p.name) { mutableStateOf(p.name) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::exportTo) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::importFrom) }
    NeonPage("Personalise", onBack) {
        MessageLine(vm)
        Card {
            H("About you")
            Field(name, "Your name (for the welcome message)", { name = it.take(40) })
            TextAction("Save name") { vm.updatePrefs { it.copy(name = name) }; vm.say("Saved") }
            Small("Interests")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Fitness", "Mindfulness", "Learning", "Career", "Money", "Relationships", "Character", "Productivity", "Reading", "Language").forEach { i ->
                    Pill(i, i in p.interests) { vm.updatePrefs { it.copy(interests = if (i in it.interests) it.interests - i else it.interests + i) } }
                }
            }
        }
        Card(Neon.Cyan) {
            H("Daily targets")
            Target("Focus", p.focusTarget, 15) { v -> vm.updatePrefs { it.copy(focusTarget = v) } }
            Target("Learning", p.learningTarget, 10) { v -> vm.updatePrefs { it.copy(learningTarget = v) } }
            Target("Mindfulness + fitness", p.wellbeingTarget, 5) { v -> vm.updatePrefs { it.copy(wellbeingTarget = v) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Body("Water: ${p.waterTarget} glasses", Neon.Text); TextAction("−") { vm.updatePrefs { it.copy(waterTarget = (it.waterTarget - 1).coerceAtLeast(1)) } }; TextAction("+") { vm.updatePrefs { it.copy(waterTarget = it.waterTarget + 1) } }
            }
            Small("Set a target to 0 to leave it out of your growth score.")
        }
        Card(Neon.Orange) {
            H("Reminders")
            Tick("Habit reminders (habits with a time)", p.remindHabits) { on -> vm.updatePrefs { it.copy(remindHabits = on) } }
            Tick("Task reminders (tasks with a time)", p.remindTasks) { on -> vm.updatePrefs { it.copy(remindTasks = on) } }
            Tick("Journal reminder at ${hhmm(p.journalReminderMin)}", p.remindJournal) { on -> vm.updatePrefs { it.copy(remindJournal = on) } }
            TextAction("Change journal time") { pickTime(ctx, p.journalReminderMin) { m -> vm.updatePrefs { it.copy(journalReminderMin = m) } } }
            Small("At most 6 reminders a day. They may come a few minutes late (Android saves battery).")
            Tick("Weekly report on Sunday evening", p.weeklyReport) { on -> vm.updatePrefs { it.copy(weeklyReport = on) } }
            Tick("Read guided sessions aloud", p.readAloud) { on -> vm.updatePrefs { it.copy(readAloud = on) } }
        }
        Card(Neon.Pink) {
            H("Privacy")
            if (JournalLock.canLock(ctx)) Tick("Lock the journal with fingerprint, face or screen lock", p.lockJournal) { on -> vm.updatePrefs { it.copy(lockJournal = on) } }
            else Small("To lock the journal, first set a screen lock (PIN, pattern or fingerprint) in your phone's settings.")
        }
        Card(Neon.Green) {
            H("Backup")
            Small("Save all Personal Development data (including your private journal) to a file you choose, and restore it later or on a new phone. Keep the file safe.")
            GradientButton("Save a backup") { export.launch("17pi-growth-backup-${java.time.LocalDate.now()}.json") }
            TextAction("Restore from a backup") { import.launch(arrayOf("application/json", "text/plain", "*/*")) }
            Small("Restoring adds or replaces records from the file; it does not delete anything else.")
        }
        Small("Everything here stays on this phone unless you save a backup or use the AI coach.")
    }
}

@Composable
private fun Target(label: String, value: Int, step: Int, set: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label: $value min a day", color = Neon.Text, modifier = Modifier.weight(1f))
        TextAction("−") { set((value - step).coerceAtLeast(0)) }
        TextAction("+") { set(value + step) }
    }
}
