package com.seventeenpi.feature.growth.life

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.seventeenpi.data.db.LifeGoalEntity
import com.seventeenpi.engine.growth.LifeContent
import com.seventeenpi.engine.growth.Money
import com.seventeenpi.engine.growth.Months
import com.seventeenpi.feature.growth.NeonPage
import com.seventeenpi.ui.components.GradientButton
import com.seventeenpi.ui.components.Neon
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val AREAS = listOf("Health", "Mind", "Learning", "Career", "Money", "Relationships", "Character", "Other")
private val HORIZONS = listOf("WEEK" to "This week", "MONTH" to "This month", "YEAR" to "This year", "LONG" to "Long term")

// ───────────────────────── Life goals & vision ─────────────────────────

@Composable
fun LifeGoalsScreen(d: LifeData, vm: LifeViewModel, onBack: () -> Unit, onDailyGoals: () -> Unit, onLesson: (String) -> Unit) {
    var editing by remember { mutableStateOf<LifeGoalEntity?>(null) }
    var vision by remember(d.prefs.vision) { mutableStateOf(d.prefs.vision) }
    var purpose by remember(d.prefs.purpose) { mutableStateOf(d.prefs.purpose) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    NeonPage("Life Goals", onBack) {
        MessageLine(vm)
        Card(Neon.Violet) {
            H("My vision")
            Small("Picture your life a few years from now. Who do you want to be? What does a good day look like?")
            Field(vision, "My vision", { vision = it.take(1000) }, single = false)
            H("My purpose")
            Small("Questions to help: What do I care about most? What do people thank me for? What problem would I love to help solve?")
            Field(purpose, "What gives my life meaning", { purpose = it.take(1000) }, single = false)
            TextAction("Save vision") { vm.updatePrefs { it.copy(vision = vision, purpose = purpose) }; vm.say("Vision saved") }
        }
        Card(Neon.Purple, onClick = onDailyGoals) { H("Daily goals"); Small("Small goals you tick off every day (with this week's progress).") }
        HORIZONS.forEach { (h, label) ->
            val list = d.lifeGoals.filter { it.horizon == h && it.doneDay == null }
            if (list.isNotEmpty()) {
                Small(label.uppercase())
                list.forEach { g -> GoalCard(d, g, vm) { editing = g } }
            }
        }
        if (d.lifeGoals.none { it.doneDay == null }) Card { Body("Add your first goal. Big goals become possible when you break them into small steps.") }
        GradientButton("Add a goal") { editing = LifeGoalEntity(0, "", "Other", "MONTH", "", null, d.today, null) }
        val done = d.lifeGoals.filter { it.doneDay != null }
        if (done.isNotEmpty()) {
            TextAction(if (showDone) "Hide achievements" else "Achievement history (${done.size})") { showDone = !showDone }
            if (showDone) done.sortedByDescending { it.doneDay }.forEach { g ->
                Card(Neon.Gold) { Body("🏆 ${g.title}"); Small("Achieved ${dayLabel(g.doneDay!!, d.today)} · ${g.area}"); TextAction("Mark not done", Neon.Muted) { vm.setLifeGoalDone(g, false) } }
            }
        }
        TextAction("How to set goals that work") { onLesson("decide") }
    }
    editing?.let { GoalDialog(it, d.today, onDismiss = { editing = null }, onDelete = { g -> vm.deleteLifeGoal(g.id); editing = null }) { g, steps -> vm.saveLifeGoal(g, steps); editing = null } }
}

@Composable
private fun GoalCard(d: LifeData, g: LifeGoalEntity, vm: LifeViewModel, onEdit: () -> Unit) {
    val steps = d.milestones.filter { it.goalId == g.id }
    var newStep by remember { mutableStateOf("") }
    Card(Neon.Violet) {
        Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { H(g.title); Small(g.area + (g.deadlineDay?.let { " · by ${dayLabel(it, d.today)}" + if (it < d.today) " (passed)" else " (${it - d.today} days left)" } ?: "")) }; TextAction("Edit", Neon.Muted, onEdit) }
        if (g.why.isNotBlank()) Small("Why: ${g.why}")
        if (steps.isNotEmpty()) {
            val pct = 100 * steps.count { it.doneDay != null } / steps.size
            Bar(pct, Neon.Violet); Small("$pct% of steps done")
        }
        steps.forEach { m -> CheckRow(m.title, m.doneDay != null, color = Neon.Violet, trailing = { TextAction("×", Neon.Muted) { vm.deleteMilestone(m.id) } }) { vm.setMilestoneDone(m.id, it) } }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Field(newStep, "Next small step", { newStep = it.take(100) }, modifier = Modifier.weight(1f))
            TextAction("Add") { if (newStep.isNotBlank()) { vm.addMilestone(g.id, newStep); newStep = "" } }
        }
        TextAction("Mark goal achieved", Neon.Gold) { vm.setLifeGoalDone(g, true) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalDialog(start: LifeGoalEntity, today: Long, onDismiss: () -> Unit, onDelete: (LifeGoalEntity) -> Unit, onSave: (LifeGoalEntity, List<String>) -> Unit) {
    val ctx = LocalContext.current
    var g by remember { mutableStateOf(start) }
    var steps by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (start.id == 0L) "New goal" else "Edit goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(g.title, "Goal", { g = g.copy(title = it.take(100)) })
                Field(g.why, "Why it matters to me", { g = g.copy(why = it.take(500)) }, single = false)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { AREAS.forEach { a -> Pill(a, g.area == a, Neon.Violet) { g = g.copy(area = a) } } }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { HORIZONS.forEach { (h, l) -> Pill(l, g.horizon == h, Neon.Violet) { g = g.copy(horizon = h) } } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextAction(g.deadlineDay?.let { "Deadline ${dayLabel(it, today)}" } ?: "Add a deadline") { pickDate(ctx, g.deadlineDay ?: today + 30) { day -> g = g.copy(deadlineDay = day) } }
                    if (g.deadlineDay != null) TextAction("×", Neon.Muted) { g = g.copy(deadlineDay = null) }
                }
                if (start.id == 0L) Field(steps, "First small steps (one per line)", { steps = it }, single = false)
            }
        },
        confirmButton = { TextButton(enabled = g.title.isNotBlank(), onClick = { onSave(g, steps.lines().map { it.trim() }.filter { it.isNotEmpty() }) }) { Text("Save") } },
        dismissButton = { Row { if (start.id != 0L) TextButton(onClick = { onDelete(start) }) { Text("Delete") }; TextButton(onClick = onDismiss) { Text("Cancel") } } },
    )
}


// ───────────────────────── Money ─────────────────────────

private val SPEND = listOf("Food", "Travel", "Bills", "Rent", "Education", "Health", "Shopping", "Family", "Entertainment", "Other")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoneyScreen(d: LifeData, vm: LifeViewModel, onBack: () -> Unit, onLesson: (String) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    NeonPage("Financial Growth", onBack) {
        MessageLine(vm)
        Small("Your own records, on this phone. Education only — not investment advice.")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Expenses", "Budget", "Savings", "Report", "Learn").forEachIndexed { i, t -> Pill(t, tab == i, Neon.Green) { tab = i } } }
        when (tab) {
            0 -> Expenses(d, vm)
            1 -> Budgets(d, vm)
            2 -> Savings(d, vm)
            3 -> MoneyReport(d)
            else -> LifeContent.lessons.filter { it.area == "Money" }.forEach { l -> Card(Neon.Green, onClick = { onLesson(l.key) }) { H(l.title); Small(l.points.first()) } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Expenses(d: LifeData, vm: LifeViewModel) {
    var amount by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("Food") }
    var note by remember { mutableStateOf("") }
    val month = d.expenses.filter { it.day >= Months.start(d.today) }
    Card(Neon.Green) {
        H("This month: ${Money.format(month.sumOf { it.paise })}")
        Field(amount, "Amount (₹)", { amount = it.take(12) })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { SPEND.forEach { c -> Pill(c, cat == c, Neon.Green) { cat = c } } }
        Field(note, "Note (optional)", { note = it.take(100) })
        GradientButton("Add expense") {
            val p = Money.parse(amount)
            if (p == null || p == 0L) vm.say("Enter an amount like 250 or 99.50") else { vm.addExpense(p, cat, note); amount = ""; note = "" }
        }
    }
    if (month.isEmpty()) Small("No expenses this month yet.")
    month.take(50).forEach { e ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Body("${Money.format(e.paise)} · ${e.category}"); Small(dayLabel(e.day, d.today) + if (e.note.isNotBlank()) " · ${e.note}" else "") }
            TextAction("Delete", Neon.Muted) { vm.deleteExpense(e.id) }
        }
    }
}

@Composable
private fun Budgets(d: LifeData, vm: LifeViewModel) {
    val spent = Money.byCategory(d.expenses.filter { it.day >= Months.start(d.today) }.map { it.category to it.paise })
    var cat by remember { mutableStateOf("Food") }
    var limit by remember { mutableStateOf("") }
    Card(Neon.Green) {
        H("Monthly budget")
        val total = d.budgets.sumOf { it.limitPaise }
        if (total > 0) { val b = Money.Budget(total, d.budgets.sumOf { spent[it.category] ?: 0 }); Small("Budgeted categories: ${Money.format(b.spent)} of ${Money.format(b.limit)}"); Bar(b.percent, if (b.over) Neon.Rose else Neon.Green) }
        d.budgets.forEach { bu ->
            val b = Money.Budget(bu.limitPaise, spent[bu.category] ?: 0)
            Body("${bu.category}: ${Money.format(b.spent)} / ${Money.format(b.limit)}" + if (b.over) " · over by ${Money.format(-b.left)}" else " · ${Money.format(b.left)} left")
            Bar(b.percent, if (b.over) Neon.Rose else Neon.Green)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { SPEND.take(5).forEach { c -> Pill(c, cat == c, Neon.Green) { cat = c } } }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { SPEND.drop(5).forEach { c -> Pill(c, cat == c, Neon.Green) { cat = c } } }
        Field(limit, "Monthly limit for $cat (₹, empty = remove)", { limit = it.take(12) })
        GradientButton("Save limit") { vm.setBudget(cat, if (limit.isBlank()) null else Money.parse(limit)); limit = "" }
    }
}

@Composable
private fun Savings(d: LifeData, vm: LifeViewModel) {
    var title by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    d.savingGoals.forEach { g ->
        var add by remember(g.id) { mutableStateOf("") }
        Card(Neon.Green) {
            H(g.title)
            val pct = if (g.targetPaise > 0) (100 * g.savedPaise / g.targetPaise).toInt() else 0
            Small("${Money.format(g.savedPaise)} of ${Money.format(g.targetPaise)} ($pct%)"); Bar(pct)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Field(add, "Amount (₹)", { add = it.take(12) }, modifier = Modifier.weight(1f))
                TextAction("Add") { Money.parse(add)?.let { vm.setSaved(g.id, g.savedPaise + it) }; add = "" }
                TextAction("Take out", Neon.Muted) { Money.parse(add)?.let { vm.setSaved(g.id, g.savedPaise - it) }; add = "" }
            }
            TextAction("Delete goal", Neon.Rose) { vm.deleteSavingGoal(g.id) }
        }
    }
    Card(Neon.Green) {
        H("New saving goal")
        Field(title, "For example: Emergency fund, New laptop", { title = it.take(60) })
        Field(target, "Target amount (₹)", { target = it.take(12) })
        GradientButton("Add") { val t = Money.parse(target); if (title.isBlank() || t == null || t == 0L) vm.say("Add a name and an amount") else { vm.addSavingGoal(title, t); title = ""; target = "" } }
    }
}

@Composable
private fun MoneyReport(d: LifeData) {
    val months = (0..5).map { i -> LocalDate.ofEpochDay(d.today).minusMonths(i.toLong()).withDayOfMonth(1).toEpochDay() }.reversed()
    Card(Neon.Green) {
        H("Spending by month (₹)")
        Bars(months.map { m -> LocalDate.ofEpochDay(m).month.getDisplayName(TextStyle.SHORT, Locale.getDefault()) to (d.expenses.filter { it.day in m..Months.end(m) }.sumOf { it.paise } / 100).toInt() }, Neon.Green)
    }
    Card(Neon.Green) {
        H("This month by category")
        val cats = Money.byCategory(d.expenses.filter { it.day >= Months.start(d.today) }.map { it.category to it.paise })
        val total = cats.values.sum().coerceAtLeast(1)
        if (cats.isEmpty()) Small("No expenses this month.")
        cats.forEach { (c, p) -> Body("$c · ${Money.format(p)}"); Bar((100 * p / total).toInt()) }
    }
}
