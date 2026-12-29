package com.seventeenpi.feature.growth.life

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import com.seventeenpi.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.data.db.ActivityKind
import com.seventeenpi.data.db.JournalEntity
import com.seventeenpi.engine.growth.LifeContent
import com.seventeenpi.engine.growth.Week
import com.seventeenpi.feature.growth.NeonPage
import com.seventeenpi.ui.components.GradientButton
import com.seventeenpi.ui.components.Neon
import kotlinx.coroutines.delay

// ───────────────────────── Mind Development ─────────────────────────

@Composable
fun MindDevScreen(d: LifeData, vm: LifeViewModel, onBack: () -> Unit, onBreathing: () -> Unit, onSession: (String) -> Unit, onMemory: () -> Unit, onJournal: () -> Unit, onChat: () -> Unit, onLesson: (String) -> Unit) {
    NeonPage("Mind Development", onBack) {
        MessageLine(vm)
        val from = Week.start(d.today)
        Card(Neon.Green) {
            H("This week")
            Row {
                Stat("${d.minutes(ActivityKind.MEDITATION, from, d.today)}m", "meditation", modifier = Modifier.weight(1f))
                Stat("${d.minutes(ActivityKind.BREATHING, from, d.today)}m", "breathing", modifier = Modifier.weight(1f))
                Stat("${d.journal.count { it.day >= from }}", "journal days", modifier = Modifier.weight(1f))
            }
        }
        MoodToday(d, vm)
        Card(Neon.Cyan, onClick = onBreathing) { H("Guided breathing"); Small("Box breathing with an animated guide.") }
        LifeContent.sessions.groupBy { it.area }.forEach { (area, list) ->
            Small(area.uppercase())
            list.forEach { s -> Card(Neon.Green, onClick = { onSession(s.key) }) { H(s.title); Small("${s.minutes} min · guided, can be read aloud") } }
        }
        Card(Neon.Violet, onClick = onMemory) { H("Memory training"); Small("Remember a list of words, then recall them. Your best score is kept for today.") }
        Card(Neon.Pink, onClick = onJournal) { H("Gratitude & reflection journal"); Small("Write what you learned, achieved and are grateful for.") }
        Card(Neon.Purple) {
            H("Emotional intelligence & stress")
            listOf("empathy", "anger", "patience").forEach { k -> LifeContent.lessons.firstOrNull { it.key == k }?.let { l -> TextAction(l.title) { onLesson(l.key) } } }
        }
        Card(Neon.Cyan, onClick = onChat) { H("Talk it out"); Small("17π Saathi, an AI support chat. Not a therapist.") }
    }
}

@Composable
private fun MoodToday(d: LifeData, vm: LifeViewModel) {
    val j = d.journal.firstOrNull { it.day == d.today }
    Card(Neon.Pink) {
        H("How do you feel today?")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { m ->
                Pill(moodLabel(m), j?.mood == m, Neon.Pink) {
                    vm.saveJournal((j ?: JournalEntity(0, d.today, "", "", "", "", "", null, "", 0)).copy(mood = m))
                }
            }
        }
        val week = d.journal.filter { it.day >= d.today - 6 && it.mood != null }.sortedBy { it.day }
        if (week.isNotEmpty()) Small("Last 7 days: " + week.joinToString(" ") { moodLabel(it.mood!!) })
    }
}

/** A guided session: one step at a time with a timer, read aloud if wanted; the minutes are logged as meditation. */
@Composable
fun SessionScreen(key: String, d: LifeData, vm: LifeViewModel, onBack: () -> Unit) {
    val s = LifeContent.sessions.firstOrNull { it.key == key } ?: run { NeonPage("Session", onBack) { Body("This session was not found.") }; return }
    val speak = rememberSpeaker()
    var step by rememberSaveable { mutableIntStateOf(-1) }
    var startedAt by rememberSaveable { mutableLongStateOf(0L) }
    var left by remember { mutableIntStateOf(s.secondsPerStep) }
    val aloud by rememberUpdatedState(d.prefs.readAloud)
    fun finish() {
        if (startedAt > 0) { vm.log(ActivityKind.MEDITATION, ((System.currentTimeMillis() - startedAt) / 60_000).toInt(), s.title); startedAt = 0 }
        speak(null)
    }
    DisposableEffect(Unit) { onDispose { finish() } }
    LaunchedEffect(step) {
        if (step in s.steps.indices) {
            if (aloud) speak(s.steps[step])
            left = s.secondsPerStep
            while (left > 0) { delay(1000); left-- }
            if (step < s.steps.size - 1) step++ else { finish(); step = s.steps.size }
        }
    }
    NeonPage(s.title, onBack) {
        Card(Neon.Green) {
            when {
                step < 0 -> {
                    Body("${s.minutes} minutes · ${s.steps.size} steps. Find a quiet place.")
                    Tick("Read the steps aloud", d.prefs.readAloud) { on -> vm.updatePrefs { it.copy(readAloud = on) } }
                    GradientButton("Begin") { startedAt = System.currentTimeMillis(); step = 0 }
                }
                step < s.steps.size -> {
                    Small("Step ${step + 1} of ${s.steps.size} · ${left}s")
                    Text(s.steps[step], color = Neon.Text, fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium)
                    Bar(100 * (s.secondsPerStep - left) / s.secondsPerStep)
                    Row { TextAction("Next step") { if (step < s.steps.size - 1) step++ else { finish(); step = s.steps.size } }; TextAction("Finish now", Neon.Muted) { finish(); step = s.steps.size } }
                }
                else -> { H("Well done."); Body("Your time is saved in Mind Development."); GradientButton("Again") { startedAt = System.currentTimeMillis(); step = 0 } }
            }
        }
        Small("Stop at any time if you feel unwell. These sessions support wellbeing; they are not medical treatment.")
    }
}

/** Memory training: 8 words for 30 seconds, then recall. */
@Composable
fun MemoryScreen(d: LifeData, onBack: () -> Unit) {
    var round by rememberSaveable { mutableIntStateOf(0) }
    var phase by rememberSaveable { mutableIntStateOf(0) } // 0 start, 1 memorise, 2 recall, 3 result
    var input by rememberSaveable { mutableStateOf("") }
    var left by remember { mutableIntStateOf(30) }
    var best by rememberSaveable { mutableIntStateOf(0) }
    val words = remember(round) { LifeContent.daily(LifeContent.words, d.today * 31 + round, 8).map { it.word } }
    LaunchedEffect(phase, round) { if (phase == 1) { left = 30; while (left > 0) { delay(1000); left-- }; phase = 2 } }
    NeonPage("Memory training", onBack) {
        Card(Neon.Violet) {
            when (phase) {
                0 -> { Body("You will see 8 words for 30 seconds. Then write as many as you remember."); Small("Tip: make a little story that links the words."); GradientButton("Start") { phase = 1 } }
                1 -> { Small("Remember these · ${left}s"); words.forEach { Text(it, color = Neon.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold) }; TextAction("I'm ready") { phase = 2 } }
                2 -> { Field(input, "Write the words you remember (spaces or commas)", { input = it }, single = false); GradientButton("Check") { phase = 3 } }
                else -> {
                    val typed = input.lowercase().split(Regex("[\\s,]+")).filter { it.isNotBlank() }.toSet()
                    val got = words.filter { it.lowercase() in typed }
                    if (got.size > best) best = got.size
                    H("${got.size} of ${words.size}")
                    Small("You remembered: ${got.joinToString().ifEmpty { "none yet — that's okay, it improves with practice" }}")
                    Small("Missed: ${(words - got.toSet()).joinToString()}")
                    Small("Best today: $best")
                    GradientButton("New round") { round++; input = ""; phase = 1 }
                }
            }
        }
    }
}

// ───────────────────────── Health & Fitness ─────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FitnessScreen(d: LifeData, vm: LifeViewModel, onBack: () -> Unit, onWorkout: (String) -> Unit) {
    var kind by remember { mutableStateOf("Walk") }
    var minutes by remember { mutableStateOf("") }
    var km by remember { mutableStateOf("") }
    var sleepH by remember { mutableStateOf("") }
    val from = Week.start(d.today)
    NeonPage("Health & Fitness", onBack) {
        MessageLine(vm)
        val wk = d.minutesByDay(setOf(ActivityKind.WORKOUT), from, d.today)
        Card(Neon.Rose) {
            H("This week")
            Row {
                Stat("${wk.values.sum()}m", "active", modifier = Modifier.weight(1f))
                Stat("${d.activities.count { it.kind == ActivityKind.WORKOUT.name && it.day >= from }}", "workouts", modifier = Modifier.weight(1f))
                Stat("${d.wellness[d.today]?.water ?: 0}/${d.prefs.waterTarget}", "water today", modifier = Modifier.weight(1f))
            }
            Bars((0..6).map { shortDay(from + it) to (wk[from + it] ?: 0) }, Neon.Rose, "m")
            val goal = d.prefs.wellbeingTarget
            if (goal > 0) Small("Your daily activity goal: $goal min (change it in Settings).")
        }
        StepsCard(d, vm)
        Card(Neon.Cyan) {
            H("Water")
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextAction("−1") { vm.addWater(-1) }
                Text("${d.wellness[d.today]?.water ?: 0} glasses", color = Neon.Text, fontSize = 20.sp, modifier = Modifier.weight(1f))
                GradientButton("+1 glass", compact = true) { vm.addWater(1) }
            }
            Bar(100 * (d.wellness[d.today]?.water ?: 0) / d.prefs.waterTarget.coerceAtLeast(1), Neon.Cyan)
        }
        Card(Neon.Violet) {
            H("Sleep")
            val last = d.wellness[d.today]?.sleepMinutes
            Small(last?.let { "Last night: ${it / 60}h ${it % 60}m (entered by you)" } ?: "How many hours did you sleep last night?")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Field(sleepH, "Hours, e.g. 7.5", { sleepH = it.take(5) }, modifier = Modifier.weight(1f))
                TextAction("Save") { sleepH.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..24.0 }?.let { vm.setSleep((it * 60).toInt()) } ?: vm.say("Enter hours between 0 and 24"); sleepH = "" }
            }
            val week = (0..6).map { shortDay(from + it) to ((d.wellness[from + it]?.sleepMinutes ?: 0) / 60) }
            if (week.any { it.second > 0 }) Bars(week, Neon.Violet, "h")
        }
        Small("WORKOUTS")
        LifeContent.workouts.forEach { w -> Card(Neon.Rose, onClick = { onWorkout(w.key) }) { H(w.title); Small("${w.minutes} min · ${w.level} · ${w.steps.size} steps") } }
        Card(Neon.Orange) {
            H("Log a walk, run or other activity")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Walk", "Run", "Cycling", "Yoga", "Sport", "Gym").forEach { k -> Pill(k, kind == k, Neon.Orange) { kind = k } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(minutes, "Minutes", { minutes = it.filter(Char::isDigit).take(3) }, modifier = Modifier.weight(1f))
                Field(km, "km (optional)", { km = it.take(5) }, modifier = Modifier.weight(1f))
            }
            GradientButton("Save") {
                val m = minutes.toIntOrNull()
                if (m == null || m <= 0) vm.say("Enter the minutes") else {
                    val dist = km.replace(',', '.').toDoubleOrNull()?.let { " · %.1f km".format(it) } ?: ""
                    vm.log(ActivityKind.WORKOUT, m, kind + dist); minutes = ""; km = ""
                }
            }
            Small("17π does not count steps or use GPS; you enter what you did.")
        }
        Card {
            H("Workout history")
            val hist = d.activities.filter { it.kind == ActivityKind.WORKOUT.name }.take(15)
            if (hist.isEmpty()) Small("Nothing yet.")
            hist.forEach { Small("${dayLabel(it.day, d.today)} · ${it.label} · ${it.minutes} min", Neon.Text) }
        }
        Small("Choose exercises that suit your body. Stop if anything hurts and ask a doctor if you have a health condition.")
    }
}

@Composable
fun WorkoutScreen(key: String, d: LifeData, vm: LifeViewModel, onBack: () -> Unit) {
    val w = LifeContent.workouts.firstOrNull { it.key == key } ?: run { NeonPage("Workout", onBack) { Body("This workout was not found.") }; return }
    val speak = rememberSpeaker()
    var step by rememberSaveable { mutableIntStateOf(-1) }
    var startedAt by rememberSaveable { mutableLongStateOf(0L) }
    var left by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    val aloud by rememberUpdatedState(d.prefs.readAloud)
    fun finish() {
        if (startedAt > 0) { vm.log(ActivityKind.WORKOUT, ((System.currentTimeMillis() - startedAt) / 60_000).toInt().coerceAtLeast(if (step >= w.steps.size) 1 else 0), w.kind); startedAt = 0 }
        speak(null)
    }
    DisposableEffect(Unit) { onDispose { finish() } }
    LaunchedEffect(step) {
        if (step in w.steps.indices) {
            val s = w.steps[step]
            if (aloud) speak("${s.name}. ${s.how}")
            left = s.seconds
            while (left > 0) { delay(1000); if (!paused) left-- }
            if (step < w.steps.size - 1) step++ else { step = w.steps.size; finish() }
        }
    }
    NeonPage(w.title, onBack) {
        Card(Neon.Rose) {
            when {
                step < 0 -> {
                    Body("${w.minutes} min · ${w.level}")
                    w.steps.forEach { Small("${it.name} · ${it.seconds}s", Neon.Text) }
                    Tick("Read the steps aloud", d.prefs.readAloud) { on -> vm.updatePrefs { it.copy(readAloud = on) } }
                    GradientButton("Start") { startedAt = System.currentTimeMillis(); step = 0 }
                }
                step < w.steps.size -> {
                    val s = w.steps[step]
                    Small("Step ${step + 1} of ${w.steps.size}")
                    Text(s.name, color = Neon.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Body(s.how)
                    Text("${left}s", color = Neon.Rose, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                    Bar(100 * (s.seconds - left) / s.seconds, Neon.Rose)
                    Row { TextAction(if (paused) "Resume" else "Pause") { paused = !paused }; TextAction("Skip") { if (step < w.steps.size - 1) step++ else { step = w.steps.size; finish() } }; TextAction("Finish", Neon.Muted) { step = w.steps.size; finish() } }
                }
                else -> { H("Workout done 💪"); Body("Saved to your workout history."); GradientButton("Again") { startedAt = System.currentTimeMillis(); step = 0 } }
            }
        }
        Small("Move at your own pace. Stop if you feel pain or dizziness.")
    }
}

/** Steps from the phone's own step sensor, after the person turns it on and allows "Physical activity". */
@Composable
private fun StepsCard(d: LifeData, vm: LifeViewModel) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val has = remember { com.seventeenpi.core.common.StepSampler.hasSensor(ctx) }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.updatePrefs { it.copy(steps = true) } else vm.say("Without the \"Physical activity\" permission 17π cannot read steps.")
    }
    LaunchedEffect(d.prefs.steps) { if (d.prefs.steps) { com.seventeenpi.core.common.StepSampler.sample(ctx); vm.refresh() } }
    val from = Week.start(d.today)
    Card(Neon.Lime) {
        H("Steps")
        when {
            !has -> Small("This phone has no step sensor, so steps can't be counted. You can still log walks below.")
            !d.prefs.steps -> {
                Small("Count steps with your phone's own step sensor. Nothing leaves the phone.")
                GradientButton("Turn on step counting") {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q && !com.seventeenpi.core.common.StepSampler.permitted(ctx)) ask.launch(android.Manifest.permission.ACTIVITY_RECOGNITION)
                    else vm.updatePrefs { it.copy(steps = true) }
                }
            }
            else -> {
                val today = d.wellness[d.today]?.steps ?: 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$today", color = Neon.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Small("goal ${d.prefs.stepTarget}")
                }
                Bar(100 * today / d.prefs.stepTarget.coerceAtLeast(1), Neon.Lime)
                Bars((0..6).map { shortDay(from + it) to ((d.wellness[from + it]?.steps ?: 0) / 100) }, Neon.Lime)
                Small("Bars in hundreds of steps. Counted from today's first check; updated about every 15 minutes, so the split between days is approximate.")
                Row {
                    TextAction("Goal −500") { vm.updatePrefs { it.copy(stepTarget = it.stepTarget - 500) } }
                    TextAction("Goal +500") { vm.updatePrefs { it.copy(stepTarget = it.stepTarget + 500) } }
                    TextAction("Turn off", Neon.Muted) { com.seventeenpi.core.common.StepSampler.reset(ctx); vm.updatePrefs { it.copy(steps = false) } }
                }
            }
        }
    }
}
