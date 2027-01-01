package com.seventeenpi.feature.growth

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.seventeenpi.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seventeenpi.data.db.ActivityKind
import com.seventeenpi.engine.growth.Durations
import com.seventeenpi.engine.growth.Week
import com.seventeenpi.ui.components.GlassCard
import com.seventeenpi.ui.components.GradientButton
import com.seventeenpi.ui.components.Neon
import com.seventeenpi.ui.components.NeonBackground
import com.seventeenpi.ui.components.ProgressRing
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** [open] opens a Personal Development module by key (see LIFE_CARDS); the four older pages keep their own callbacks. */
data class GrowthNav(val skills: () -> Unit, val goals: () -> Unit, val mind: () -> Unit, val productivity: () -> Unit, val open: (String) -> Unit = {})

@Composable
internal fun NeonPage(title: String, onBack: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    NeonBackground {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Neon.Text) }
                Text(title, color = Neon.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            PageBanner(title)
            content()
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** The module's photo across the top of its page (pd_<name>_wide, 1440 x 720, same Commons photos as the hub cards). */
@Composable
private fun PageBanner(title: String) {
    val name = LIFE_CARDS.firstOrNull { it.title == title }?.photo ?: return
    val res = pdPhoto(name + "_wide")
    if (res == 0) return
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(res), null,
        Modifier.fillMaxWidth().aspectRatio(2.2f).clip(RoundedCornerShape(22.dp)),
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
    )
}

@Composable
internal fun Muted(text: String) = Text(text, color = Neon.Muted, fontSize = 14.sp)

@Composable
internal fun NeonField(value: String, label: String, onValue: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value, onValue, modifier, label = { Text(label) }, singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Neon.Text, unfocusedTextColor = Neon.Text, focusedBorderColor = Neon.Violet,
            unfocusedBorderColor = Neon.Muted, focusedLabelColor = Neon.Violet, unfocusedLabelColor = Neon.Muted, cursorColor = Neon.Violet,
        ),
    )
}

/** Mon..Sun bars for a week of minutes. */
@Composable
internal fun WeekBars(today: Long, perDay: Map<Long, Int>, color: Color) {
    val from = Week.start(today)
    val max = (perDay.values.maxOrNull() ?: 0).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        for (i in 0..6) {
            val d = from + i
            val m = perDay[d] ?: 0
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (m > 0) "$m" else "", color = Neon.Muted, fontSize = 10.sp)
                Box(Modifier.fillMaxWidth().height((70f * m / max).dp.coerceAtLeast(3.dp)).clip(RoundedCornerShape(6.dp))
                    .background(if (d > today) com.seventeenpi.ui.components.Neon.Track else color))
                Text(LocalDate.ofEpochDay(d).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2), color = if (d == today) Neon.Text else Neon.Muted, fontSize = 11.sp)
            }
        }
    }
}

/** A running timer that logs its minutes when stopped or when the screen is left. */
@Composable
internal fun SessionTimer(kind: ActivityKind, label: String, targetMinutes: Int?, accent: Color, vm: GrowthViewModel, onDone: () -> Unit = {}) {
    var startedAt by rememberSaveable { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val running = startedAt > 0
    val currentLabel by rememberUpdatedState(label)
    fun stop() {
        if (startedAt > 0) {
            val min = ((System.currentTimeMillis() - startedAt) / 60_000).toInt()
            vm.log(kind, min, currentLabel)
            startedAt = 0
            onDone()
        }
    }
    LaunchedEffect(running) { while (running) { now = System.currentTimeMillis(); delay(500) } }
    DisposableEffect(Unit) { onDispose { stop() } }
    val elapsedSec = if (running) ((now - startedAt) / 1000).coerceAtLeast(0) else 0
    if (running && targetMinutes != null && elapsedSec >= targetMinutes * 60L) LaunchedEffect(Unit) { stop() }
    val shownSec = if (targetMinutes != null && running) (targetMinutes * 60L - elapsedSec).coerceAtLeast(0) else elapsedSec
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("%02d:%02d".format(shownSec / 60, shownSec % 60), color = accent, fontSize = 48.sp, fontWeight = FontWeight.Bold)
        GradientButton(if (running) "Stop and save" else "Start") { if (running) stop() else { startedAt = System.currentTimeMillis(); now = startedAt } }
        Muted(if (running) "Time is saved on this phone when you stop (whole minutes)." else "Only the minutes are saved, on this phone.")
    }
}

// ---------------- Hub ----------------

/**
 * A photo of the Personal Development section, by name in res/drawable-nodpi (pd_header, pd_learn, pd_goals, pd_mind,
 * pd_productivity). Photos are added as files only, each with its source and licence in docs/PHOTOS.md; until a photo is
 * there, its card shows its own colours and icon instead, so nothing breaks.
 */
/** Credit the photos' licences ask for (docs/PHOTOS.md); the photos are cropped and resized. */
const val PHOTO_CREDITS = "Photos from Wikimedia Commons (cropped): header Jugni, CC BY-SA 3.0 · Learn Oa.coello, CC BY-SA 4.0 · " +
    "Goals Wacky1976, CC BY-SA 4.0 · Mind SadahamYathra, CC0 · Productivity Lauren Mancke, CC0 · " +
    "Fitness European Commission (Christophe Licoppe), CC BY 4.0 · Career and Habits Shixart1985, CC BY 2.0 · Finance stevepb, CC0 · " +
    "Relationships Michael Philip Manheim (US National Archives), public domain · Character U.S. Fish and Wildlife Service, public domain · " +
    "Coach Athulvis, CC BY-SA 4.0 · Journal Kristin Hardwick, CC0 · Challenges Joshua Tree National Park, public domain · Analytics asawin, CC0 · " +
    "Self Improvement Joseph Chan, CC0 · Communication Valerie Hinojosa, CC BY-SA 2.0 · Spiritual Mark Fischer, CC BY-SA 2.0 · Creativity Jay Mambrasar, CC BY-SA 4.0"

@Composable
internal fun pdPhoto(name: String): Int {
    val ctx = LocalContext.current
    return remember(name) { ctx.resources.getIdentifier(name, "drawable", ctx.packageName) }
}

@Composable
fun DevelopmentScreen(vm: GrowthViewModel, nav: GrowthNav, onBack: (() -> Unit)? = null, lifeVm: com.seventeenpi.feature.growth.life.LifeViewModel? = null) {
    val s by vm.state.collectAsStateWithLifecycle()
    val life = lifeVm?.data?.collectAsStateWithLifecycle()?.value ?: com.seventeenpi.feature.growth.life.LifeData()
    DevelopmentContent(s, nav, onBack, life)
}

/** The 18 modules on the hub: key, photo, icon, title, line, two colours. */
data class LifeCard(val key: String, val photo: String, val icon: ImageVector, val title: String, val line: String, val c1: Color, val c2: Color)

val LIFE_CARDS = listOf(
    LifeCard("self", "pd_self", Icons.Rounded.SelfImprovement, "Self Improvement", "Know yourself, small daily wins, discipline", Color(0xFF0F766E), Color(0xFF2DD4BF)),
    LifeCard("mind", "pd_mind", Icons.Rounded.Spa, "Mind Development", "Meditation, breathing, focus, mood and memory", Color(0xFF047857), Color(0xFF14B8A6)),
    LifeCard("fitness", "pd_fitness", Icons.Rounded.FitnessCenter, "Health & Fitness", "Workouts, walks, water and sleep", Color(0xFFBE123C), Color(0xFFFB7185)),
    LifeCard("learning", "pd_learn", Icons.Rounded.AutoStories, "Knowledge & Learning", "Courses, reading, words and daily quiz", Color(0xFF1D4ED8), Color(0xFF0EA5E9)),
    LifeCard("career", "pd_career", Icons.Rounded.Work, "Career & Skills", "Roadmaps, interviews, speaking, writing", Color(0xFF1E3A8A), Color(0xFF6366F1)),
    LifeCard("communication", "pd_communication", Icons.Rounded.RecordVoiceOver, "Communication Skills", "Speak clearly, listen well, present with confidence", Color(0xFF0369A1), Color(0xFF38BDF8)),
    LifeCard("productivity", "pd_productivity", Icons.Rounded.BarChart, "Productivity", "Planner, to-dos, Pomodoro and reports", Color(0xFFC2410C), Color(0xFFF59E0B)),
    LifeCard("habits", "pd_habits", Icons.Rounded.TaskAlt, "Habit Tracker", "Build good habits, reduce bad ones", Color(0xFF15803D), Color(0xFF4ADE80)),
    LifeCard("goals", "pd_goals", Icons.Rounded.TrackChanges, "Life Goals", "Vision, goals, steps and deadlines", Color(0xFF6D28D9), Color(0xFFC026D3)),
    LifeCard("money", "pd_finance", Icons.Rounded.Savings, "Financial Growth", "Expenses, budget, savings and lessons", Color(0xFF065F46), Color(0xFF10B981)),
    LifeCard("relationships", "pd_relationships", Icons.Rounded.Groups, "Relationships", "Family, listening and communication", Color(0xFFBE185D), Color(0xFFF472B6)),
    LifeCard("character", "pd_character", Icons.Rounded.VolunteerActivism, "Character Development", "Kindness, patience, honesty and respect", Color(0xFF9D174D), Color(0xFFF59E0B)),
    LifeCard("spiritual", "pd_spiritual", Icons.Rounded.Favorite, "Spiritual Development", "Gratitude, patience, honesty and good character", Color(0xFF14532D), Color(0xFF86EFAC)),
    LifeCard("creativity", "pd_creativity", Icons.Rounded.Palette, "Creativity & Mindset", "Growth mindset, new ideas, curiosity", Color(0xFF9333EA), Color(0xFFF472B6)),
    LifeCard("coach", "pd_coach", Icons.Rounded.Psychology, "AI Life Coach", "Plans and weekly reviews from your data", Color(0xFF4C1D95), Color(0xFF8B5CF6)),
    LifeCard("journal", "pd_journal", Icons.Rounded.EditNote, "Daily Journal", "Learned, achieved, grateful — private", Color(0xFF7C2D12), Color(0xFFEA580C)),
    LifeCard("challenges", "pd_challenges", Icons.Rounded.EmojiEvents, "Challenges & Achievements", "7, 21 and 30-day challenges, badges", Color(0xFFA16207), Color(0xFFFBBF24)),
    LifeCard("analytics", "pd_analytics", Icons.Rounded.Insights, "Personal Analytics", "Trends, consistency and insights", Color(0xFF0E7490), Color(0xFF22D3EE)),
)

@Composable
fun DevelopmentContent(s: GrowthUi, nav: GrowthNav, onBack: (() -> Unit)? = null, life: com.seventeenpi.feature.growth.life.LifeData = com.seventeenpi.feature.growth.life.LifeData()) {
    NeonBackground {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
            // Header: a photo (when added) under the title, fading into the page
            Box(Modifier.fillMaxWidth().height(210.dp)) {
                val header = pdPhoto("pd_header")
                if (header != 0) Image(painterResource(header), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF3B2A6B), Color(0xFF7C3AED).copy(alpha = 0.55f), Color(0xFFF59E0B).copy(alpha = 0.35f)))))
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33000000), Color(0x22000000), Neon.Bg))))
                Column(Modifier.align(Alignment.BottomStart).statusBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp)) {
                    if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
                    Text("Personal Development", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("Build a better you, every day. Everything here stays on this phone.", color = Color.White.copy(alpha = 0.88f), fontSize = 14.sp, lineHeight = 19.sp)
                }
            }
            Column(Modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TodayCard(s, life, nav)
                com.seventeenpi.feature.growth.life.ForYouCard(life) { nav.open(it) }
                WeekCard(s)
                LIFE_CARDS.forEach { c -> PhotoCard(c.photo, c.icon, c.title, c.line, c.c1, c.c2) { nav.open(c.key) } }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Text("Personalise, reminders and backup", color = Neon.Cyan, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { nav.open("settings") }.padding(10.dp))
                }
                if (pdPhoto("pd_learn") != 0) Text(PHOTO_CREDITS, color = Neon.Muted.copy(alpha = 0.8f), fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

/** Today at a glance, from recorded data only: progress, score, streak, time today and what is next. */
@Composable
private fun TodayCard(s: GrowthUi, d: com.seventeenpi.feature.growth.life.LifeData, nav: GrowthNav) {
    val hour = java.time.LocalTime.now().hour
    val hello = when (hour) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; in 17..21 -> "Good evening"; else -> "Hello" }
    val name = d.prefs.name.ifBlank { null }
    GlassCard(Neon.Cyan, Modifier.fillMaxWidth(), onClick = { nav.open("analytics") }) {
        Text(hello + (name?.let { ", $it" } ?: ""), color = Neon.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        val pct = d.todayPercent()
        val dailyGoals = s.goals.size; val dailyDone = s.goals.count { (it.id to s.today) in s.checks }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            DashStat(pct?.let { "$it%" } ?: "—", "today", Modifier.weight(1f))
            DashStat(d.growthScore(s.week.goals.completionPercent)?.toString() ?: "—", "growth score", Modifier.weight(1f))
            DashStat("${d.bestCurrentStreak()}", "best streak", Modifier.weight(1f))
        }
        val (hd, hc) = d.habitsToday()
        val t = d.today
        fun m(vararg k: ActivityKind) = k.sumOf { d.minutes(it, t, t) }
        Text("Habits $hc/$hd · Daily goals $dailyDone/$dailyGoals · Tasks ${d.tasksFor(t).count { d.isTaskDone(it, t) }}/${d.tasksFor(t).size}", color = Neon.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        Text("Today: focus ${m(ActivityKind.FOCUS)}m · learning ${m(ActivityKind.LEARNING, ActivityKind.READING)}m · mindfulness ${m(ActivityKind.BREATHING, ActivityKind.MEDITATION)}m · fitness ${m(ActivityKind.WORKOUT)}m", color = Neon.Muted, fontSize = 13.sp)
        val monthPct = d.habitWeekPercent(com.seventeenpi.engine.growth.Months.start(t), t)
        if (monthPct != null) Text("This month: $monthPct% of habit days done", color = Neon.Muted, fontSize = 13.sp)
        val next = d.tasksFor(t).filter { !d.isTaskDone(it, t) }.take(3)
        if (next.isNotEmpty()) Text("Next: " + next.joinToString(" · ") { it.title }, color = Neon.Text, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        if (pct == null && d.habits.isEmpty() && d.tasks.isEmpty()) Text("Start with one habit or one task — your numbers appear here as you go.", color = Neon.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun DashStat(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Neon.Cyan, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Neon.Muted, fontSize = 12.sp)
    }
}

/** This week, from the real data only: goal ring, days all goals met, focus, learning and calm breathing time. */
@Composable
private fun WeekCard(s: GrowthUi) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        Modifier.fillMaxWidth().shadow(14.dp, shape, ambientColor = Neon.Purple, spotColor = Neon.Purple).clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF2A2350).copy(alpha = 0.92f), Color(0xFF1A1838).copy(alpha = 0.92f))))
            .border(1.5.dp, Brush.linearGradient(listOf(Neon.Purple.copy(alpha = 0.8f), Color.White.copy(alpha = 0.12f), Neon.Purple.copy(alpha = 0.5f))), shape)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(104.dp).background(Brush.radialGradient(listOf(Neon.Purple.copy(alpha = 0.35f), Color.Transparent)), CircleShape), contentAlignment = Alignment.Center) {
            ProgressRing(s.week.goals.completionPercent, 96.dp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("This week", color = Neon.Text, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            WeekLine("Goals", s.week.goals.completionPercent?.let { "$it% done" } ?: "add a goal to start")
            WeekLine("Days all goals met", "${s.week.goals.daysAllDone}/7")
            WeekLine("Focus", Durations.minutes(s.week.focusMinutes))
            WeekLine("Learning", Durations.minutes(s.week.learningMinutes))
            WeekLine("Calm breathing", Durations.minutes(s.week.breathingMinutes))
        }
    }
}

@Composable
private fun WeekLine(label: String, value: String) {
    Text(
        androidx.compose.ui.text.buildAnnotatedString {
            append("$label: ")
            pushStyle(androidx.compose.ui.text.SpanStyle(color = Neon.Text, fontWeight = FontWeight.SemiBold)); append(value); pop()
        },
        color = Neon.Muted, fontSize = 14.sp, lineHeight = 18.sp,
    )
}

/** A feature card: its own photo on the left fading into its colours, title, short line and an arrow. */
@Composable
private fun PhotoCard(photo: String, icon: ImageVector, title: String, subtitle: String, c1: Color, c2: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val res = pdPhoto(photo)
    Box(
        Modifier.fillMaxWidth().height(124.dp).shadow(8.dp, shape, ambientColor = c2, spotColor = c2).clip(shape)
            .background(Brush.horizontalGradient(listOf(c1, c2)))
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.45f), c2.copy(alpha = 0.6f))), shape)
            .clickable(role = Role.Button, onClickLabel = "Open $title", onClick = onClick),
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(0.38f)) {
            if (res != 0) Image(painterResource(res), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent))), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(46.dp))
            }
            // the photo fades into the card's colour
            if (res != 0) Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0.45f to Color.Transparent, 1f to c1)))
        }
        Row(Modifier.fillMaxSize().padding(start = 0.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.fillMaxWidth(0.37f))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 18.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.92f)), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c1, modifier = Modifier.size(24.dp))
            }
        }
    }
}

// ---------------- Learn new skills ----------------

@Composable
fun SkillsScreen(vm: GrowthViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    var newSkill by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    NeonPage("Learn New Skills", onBack) {
        Muted("Add a skill (for example English, Quran, coding), pick it and time your practice.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            NeonField(newSkill, "New skill", { newSkill = it }, Modifier.weight(1f))
            IconButton(onClick = { vm.addSkill(newSkill); newSkill = "" }) { Icon(Icons.Rounded.Add, "Add skill", tint = Neon.Cyan) }
        }
        if (s.skills.isEmpty()) Muted("No skills yet.")
        for (skill in s.skills) {
            val on = selected == skill.name
            GlassCard(if (on) Neon.Cyan else Neon.Blue, Modifier.fillMaxWidth(), padding = PaddingValues(12.dp), onClick = { selected = skill.name }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(skill.name, color = Neon.Text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Muted("This week: ${Durations.minutes((s.learning[skill.name] ?: 0).toLong())}")
                    }
                    IconButton(onClick = { if (selected == skill.name) selected = null; vm.deleteSkill(skill.id) }) { Icon(Icons.Rounded.Close, "Remove ${skill.name}", tint = Neon.Muted) }
                }
            }
        }
        val sel = selected
        if (sel != null) GlassCard(Neon.Cyan, Modifier.fillMaxWidth()) {
            Text("Practising: $sel", color = Neon.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            SessionTimer(ActivityKind.LEARNING, sel, null, Neon.Cyan, vm)
        }
    }
}

// ---------------- Goals ----------------

@Composable
fun GoalsScreen(vm: GrowthViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    var newGoal by rememberSaveable { mutableStateOf("") }
    NeonPage("Achieve Your Goals", onBack) {
        Muted("Daily goals: tick each one when you have done it today.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            NeonField(newGoal, "New daily goal", { newGoal = it }, Modifier.weight(1f))
            IconButton(onClick = { vm.addGoal(newGoal); newGoal = "" }) { Icon(Icons.Rounded.Add, "Add goal", tint = Neon.Violet) }
        }
        if (s.goals.isEmpty()) Muted("No goals yet. Add one above.")
        for (goal in s.goals) {
            val done = (goal.id to s.today) in s.checks
            GlassCard(if (done) Neon.Green else Neon.Purple, Modifier.fillMaxWidth(), padding = PaddingValues(12.dp), onClick = { vm.setDone(goal.id, !done) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, if (done) "Done" else "Not done", tint = if (done) Neon.Lime else Neon.Muted, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(goal.title, color = Neon.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        val daysDone = (Week.start(s.today)..s.today).count { (goal.id to it) in s.checks }
                        Muted("Done on $daysDone of ${Week.elapsed(s.today)} days this week")
                    }
                    IconButton(onClick = { vm.removeGoal(goal.id) }) { Icon(Icons.Rounded.Close, "Remove ${goal.title}", tint = Neon.Muted) }
                }
            }
        }
        GlassCard(Neon.Purple, Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(s.week.goals.completionPercent, 90.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("Goals met", color = Neon.Text, fontWeight = FontWeight.Bold)
                    Muted("${s.week.goals.daysAllDone}/7 days with every goal done")
                }
            }
        }
    }
}

// ---------------- Mind & Health: calm breathing ----------------

@Composable
fun MindScreen(vm: GrowthViewModel, onBack: () -> Unit, onChat: () -> Unit = {}) {
    val s by vm.state.collectAsStateWithLifecycle()
    var minutes by rememberSaveable { mutableStateOf(3) }
    var startedAt by rememberSaveable { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val running = startedAt > 0
    LaunchedEffect(running) { while (running) { now = System.currentTimeMillis(); delay(100) } }
    fun finish() {
        if (startedAt > 0) { vm.log(ActivityKind.BREATHING, ((System.currentTimeMillis() - startedAt) / 60_000).toInt()); startedAt = 0 }
    }
    DisposableEffect(Unit) { onDispose { finish() } }
    val elapsed = if (running) now - startedAt else 0L
    if (running && elapsed >= minutes * 60_000L) LaunchedEffect(Unit) { finish() }
    // Box breathing: 4 s in, 4 s hold, 4 s out, 4 s hold.
    val phase = ((elapsed / 4000) % 4).toInt()
    val target = when (phase) { 0 -> 1f; 1 -> 1f; 2 -> 0.45f; else -> 0.45f }
    val scale by animateFloatAsState(if (running) target else 0.6f, tween(if (running) 4000 else 400, easing = FastOutSlowInEasing), label = "breath")
    NeonPage("Mind & Health", onBack) {
        GradientButton("Talk to 17π Saathi (AI support chat)", Modifier.fillMaxWidth(), onClick = onChat)
        Muted("Calm box breathing: breathe in 4 seconds, hold 4, out 4, hold 4. Stop if you feel unwell.")
        Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(220.dp).scale(scale)) {
                drawCircle(Brush.radialGradient(listOf(Neon.Lime.copy(alpha = 0.55f), Neon.Green.copy(alpha = 0.15f))))
                drawCircle(Neon.Lime, style = Stroke(3.dp.toPx()))
            }
            Text(if (!running) "Ready" else listOf("Breathe in", "Hold", "Breathe out", "Hold")[phase], color = Neon.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        if (!running) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (m in listOf(1, 3, 5)) {
                Text(
                    "$m min", color = if (m == minutes) Color.White else Neon.Muted, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(CircleShape).background(if (m == minutes) Neon.Green else com.seventeenpi.ui.components.Neon.Track).clickable { minutes = m }.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        GradientButton(if (running) "Stop" else "Start breathing") { if (running) finish() else { startedAt = System.currentTimeMillis(); now = startedAt } }
        GlassCard(Neon.Green, Modifier.fillMaxWidth()) {
            Text("Calm minutes this week", color = Neon.Text, fontWeight = FontWeight.Bold)
            WeekBars(s.today, s.breathingByDay, Neon.Green)
        }
    }
}

// ---------------- Productivity: focus timer ----------------

@Composable
fun ProductivityScreen(vm: GrowthViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    var minutes by rememberSaveable { mutableStateOf(25) }
    var key by remember { mutableStateOf(0) }
    NeonPage("Productivity", onBack) {
        Muted("Pick a focus length, start, and put the phone aside. Minutes are saved when it ends or you stop.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (m in listOf(15, 25, 45, 60)) {
                Text(
                    "$m min", color = if (m == minutes) Color.White else Neon.Muted, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(CircleShape).background(if (m == minutes) Neon.Orange else com.seventeenpi.ui.components.Neon.Track).clickable { minutes = m; key++ }.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        GlassCard(Neon.Orange, Modifier.fillMaxWidth()) {
            androidx.compose.runtime.key(key) { SessionTimer(ActivityKind.FOCUS, "", minutes, Neon.Orange, vm) }
        }
        GlassCard(Neon.Orange, Modifier.fillMaxWidth()) {
            Text("Focus this week: ${Durations.minutes(s.week.focusMinutes)}", color = Neon.Text, fontWeight = FontWeight.Bold)
            WeekBars(s.today, s.focusByDay, Neon.Orange)
        }
    }
}
