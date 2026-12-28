package com.seventeenpi.feature.growth.life

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.seventeenpi.container
import com.seventeenpi.core.community.Supabase
import com.seventeenpi.data.db.ActivityKind
import com.seventeenpi.engine.CrisisCheck
import com.seventeenpi.engine.growth.HabitStats
import com.seventeenpi.engine.growth.Week
import com.seventeenpi.feature.growth.NeonPage
import com.seventeenpi.ui.components.GradientButton
import com.seventeenpi.ui.components.Neon
import kotlinx.coroutines.launch

/**
 * The summary the coach may see, built only from recorded numbers and titles. Journal text and money details are
 * never included. The person sees exactly this text before anything is sent.
 */
internal fun coachSummary(d: LifeData): String = buildString {
    val from = Week.start(d.today)
    appendLine("This week (Monday to today, ${d.today - from + 1} days):")
    if (d.habits.isEmpty()) appendLine("- No habits set up.")
    d.habits.forEach { h ->
        val r = HabitStats.range(from, d.today, d.today, h.createdDay, h.mask, d.habitChecks[h.id] ?: emptySet())
        appendLine("- Habit \"${h.name}\"${if (h.reduce) " (to reduce)" else ""}: ${r.done}/${r.scheduled} days, streak ${HabitStats.streak(d.today, h.createdDay, h.mask, d.habitChecks[h.id] ?: emptySet())}")
    }
    appendLine("- Tasks completed: ${(from..d.today).sumOf { d.doneByDay[it] ?: 0 }}; open today: ${d.tasksFor(d.today).count { !d.isTaskDone(it, d.today) }}")
    fun m(k: ActivityKind) = d.minutes(k, from, d.today)
    appendLine("- Minutes: focus ${m(ActivityKind.FOCUS)} (target ${d.prefs.focusTarget}/day), learning ${m(ActivityKind.LEARNING) + m(ActivityKind.READING)} (target ${d.prefs.learningTarget}/day), mindfulness ${m(ActivityKind.BREATHING) + m(ActivityKind.MEDITATION)}, fitness ${m(ActivityKind.WORKOUT)}")
    val goals = d.lifeGoals.filter { it.doneDay == null }
    if (goals.isEmpty()) appendLine("- No active life goals.")
    goals.take(8).forEach { g ->
        val s = d.milestones.filter { it.goalId == g.id }
        appendLine("- Goal \"${g.title}\" (${g.area}${g.deadlineDay?.let { ", ${it - d.today} days left" } ?: ""}): ${s.count { it.doneDay != null }}/${s.size} steps done")
    }
    appendLine("- Journal entries this week: ${d.journal.count { it.day >= from }} (their text is private and not shared)")
    if (d.prefs.careerGoal.isNotBlank()) appendLine("- Career goal: ${d.prefs.careerGoal}")
    if (d.prefs.interests.isNotEmpty()) appendLine("- Interests: ${d.prefs.interests.joinToString()}")
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CoachScreen(d: LifeData, vm: LifeViewModel, onBack: () -> Unit, onCommunity: () -> Unit) {
    val community = LocalContext.current.container.community
    val scope = rememberCoroutineScope()
    val turns = remember { mutableStateListOf<Pair<Boolean, String>>() }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var showSummary by remember { mutableStateOf(false) }
    var crisis by remember { mutableStateOf(false) }
    val summary = coachSummary(d)

    fun send(text: String) {
        if (CrisisCheck.needsHelp(text)) crisis = true
        turns += true to text; busy = true; problem = null
        scope.launch {
            runCatching { community.supportChat(turns.toList(), "coach", summary) }
                .onSuccess { turns += false to it }
                .onFailure { e ->
                    problem = when ((e as? Supabase.ApiException)?.status) {
                        503, 404 -> "The AI coach is not switched on yet by 17π. Your plans and numbers here still work without it."
                        429 -> "You reached today's AI limit. It opens again tomorrow."
                        401 -> "Please sign in to the community again."
                        else -> "Could not reach the coach. Check the internet and try again."
                    }
                }
            busy = false
        }
    }

    NeonPage("AI Life Coach", onBack) {
        Card(Neon.Purple) {
            Body("Your coach helps you plan, beat procrastination and review your week, using only what you recorded in 17π.")
            Small("Not a therapist, doctor or financial adviser. Chats are not saved.")
        }
        if (crisis) Card(Neon.Rose) { Body("If you might hurt yourself, please get help now: ${CrisisCheck.HELP}. Talk to someone you trust.") }
        when {
            !community.isSignedIn() -> Card { Body("Sign in to the 17π community to use the AI coach."); GradientButton("Open community", onClick = onCommunity) }
            !d.prefs.coachConsent -> Card(Neon.Gold) {
                H("Before you start")
                Body("To give useful advice, the coach is sent a short summary of your recorded numbers and titles (habits, tasks, goals, minutes). Your journal text and money records are never sent. The summary goes to 17π's server and an AI provider to write the answer; it is not stored there.")
                TextAction("See exactly what is shared") { showSummary = true }
                GradientButton("I agree, start") { vm.updatePrefs { it.copy(coachConsent = true) } }
            }
            else -> {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("Weekly summary", false) { if (!busy) send("Please write my weekly progress summary with 2–3 actions for next week.") }
                    Pill("Make a plan", false) { if (!busy) send("Help me make a simple growth plan for the next 7 days based on my goals.") }
                    Pill("I'm procrastinating", false) { if (!busy) send("I keep procrastinating. Help me start today with something small.") }
                    Pill("Suggest a habit", false) { if (!busy) send("Suggest one realistic habit for me and how to start it.") }
                }
                turns.forEach { (mine, text) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                        Box(Modifier.widthIn(max = 310.dp).background(if (mine) Neon.Purple.copy(alpha = 0.45f) else Neon.Glass, RoundedCornerShape(16.dp)).padding(12.dp)) { Body(text) }
                    }
                }
                if (busy) Small("Coach is thinking…")
                problem?.let { Card(Neon.Rose) { Body(it) } }
                Field(input, "Ask your coach…", { input = it.take(2000) }, single = false)
                GradientButton("Send") { if (input.isNotBlank() && !busy) { val t = input.trim(); input = ""; send(t) } }
                Row { TextAction("What is shared?", Neon.Muted) { showSummary = true }; TextAction("Stop sharing", Neon.Muted) { vm.updatePrefs { it.copy(coachConsent = false) } } }
            }
        }
    }
    if (showSummary) AlertDialog(
        onDismissRequest = { showSummary = false },
        title = { Text("Shared with the coach") },
        text = { Text(summary) },
        confirmButton = { TextButton(onClick = { showSummary = false }) { Text("Close") } },
    )
}
