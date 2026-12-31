package com.seventeenpi.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.R
import com.seventeenpi.data.db.ActivityKind
import com.seventeenpi.engine.BlockSchedule
import com.seventeenpi.feature.growth.life.LifeData
import com.seventeenpi.ui.i18n.Text
import java.time.LocalTime

/** Where the home screen's buttons go. */
data class HomeNav(
    val premium: () -> Unit, val alerts: () -> Unit, val focus: () -> Unit, val plan: () -> Unit, val progress: () -> Unit,
    val allCategories: () -> Unit, val category: (String) -> Unit, val community: () -> Unit,
    val blockApps: () -> Unit, val blockWebsites: () -> Unit, val shorts: () -> Unit, val blockImages: () -> Unit, val moreTools: () -> Unit,
)

private val Ink = Color(0xFF15192E)
private val Green = Color(0xFF34C21B)
private val GreenDark = Color(0xFF1E9E12)
private val PageBg = Color(0xFFF3F6F1)

/**
 * Home (Dec 2026, from the owner's monk design): greeting over the mountain-monastery picture, focus timer, the next
 * plan, today's progress, categories, quick tools and Premium. Every number is from what the person recorded.
 */
@Composable
fun HomeScreen(d: LifeData, schedules: List<BlockSchedule>, alerts: Int, nav: HomeNav) {
    Box(Modifier.fillMaxSize().background(PageBg)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Hero(alerts, nav)
            Column(Modifier.offset(y = (-26).dp).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FocusCard(d, nav.focus)
                PlanCard(d, schedules, nav.plan)
                ProgressCard(d, nav.progress)
                Spacer(Modifier.height(2.dp))
                SectionHeader("🍀", "Popular Category", nav.allCategories)
                Categories(nav)
                SectionHeader("🔧", "Quick Tools", nav.moreTools)
                QuickTools(nav)
                PremiumBanner(nav.premium)
            }
        }
    }
}

// ───────────────────────── hero ─────────────────────────

@Composable
private fun Hero(alerts: Int, nav: HomeNav) {
    val hour = LocalTime.now().hour
    val hello = when (hour) { in 5..11 -> "Good Morning!"; in 12..16 -> "Good Afternoon!"; else -> "Good Evening!" }
    // tall enough for the greeting and the quote on every phone; the picture is cropped at the left, keeping the monk
    Box(Modifier.fillMaxWidth().height(330.dp)) {
        Image(painterResource(R.drawable.home_hero), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = androidx.compose.ui.BiasAlignment(0.55f, -1f))
        // gentle light at the left for readable text, and a fade into the page at the bottom
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.White.copy(alpha = 0.28f), 0.55f to Color.Transparent)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.78f to Color.Transparent, 1f to PageBg)))
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.shadow(6.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Wordmark()
                }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.clip(CircleShape).background(Color(0xFF14204A).copy(alpha = 0.88f)).clickable(role = Role.Button, onClick = nav.premium)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.WorkspacePremium, null, tint = Color(0xFFFFC83D), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Premium", color = Color(0xFFFFC83D), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF14204A).copy(alpha = 0.88f)).clickable(role = Role.Button, onClick = nav.alerts), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Notifications, "Alerts", tint = Color.White, modifier = Modifier.size(22.dp))
                    if (alerts > 0) Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(9.dp).clip(CircleShape).background(Color(0xFFEF4444)))
                }
            }
            Spacer(Modifier.height(16.dp))
            // text stays on the left (sky side) so it never covers the monk
            Text("$hello 👋", color = Ink, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false, modifier = Modifier.fillMaxWidth(0.72f))
            Text("Focus. Learn. Grow.", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Box(Modifier.padding(top = 3.dp).width(84.dp).height(3.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFFFFC83D), Color(0xFFFFC83D).copy(alpha = 0f)))))
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xFFF1F8E6).copy(alpha = 0.92f)).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Spa, null, tint = GreenDark, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("“A better you\nstarts with small steps.”", color = Ink, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun Wordmark() {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("1", color = Color(0xFFE11D48), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text("7", color = Color(0xFFF59E0B), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text("π", color = Color(0xFF7C3AED), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
    }
}

// ───────────────────────── cards ─────────────────────────

@Composable
private fun FocusCard(d: LifeData, onStart: () -> Unit) {
    val today = d.minutes(ActivityKind.FOCUS, d.today, d.today)
    val goal = d.prefs.focusTarget
    val p = if (goal > 0) (today.toFloat() / goal).coerceIn(0f, 1f) else 0f
    Row(
        Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF3C4A2E).copy(alpha = 0.92f), Color(0xFF26301F).copy(alpha = 0.95f))))
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(26.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 9.dp.toPx()
                drawArc(Color.White.copy(alpha = 0.18f), 0f, 360f, false, style = Stroke(w))
                drawArc(Brush.sweepGradient(listOf(Color(0xFF8BF06A), Green, Color(0xFF8BF06A))), -90f, 360f * maxOf(p, 0.02f), false, style = Stroke(w, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${today}m", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(if (goal > 0) "of ${goal}m goal" else "Focus Goal", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
            }
        }
        Box(Modifier.padding(horizontal = 10.dp).width(1.dp).height(60.dp).background(Color.White.copy(alpha = 0.4f)))
        Column(Modifier.weight(1f)) {
            Text("Focus Timer", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            Text("Stay focused and avoid distractions", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, lineHeight = 16.sp)
        }
        Column(
            Modifier.shadow(8.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF5BE33A), GreenDark))).clickable(role = Role.Button, onClick = onStart)
                .padding(horizontal = 11.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(28.dp))
            Text("Start", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** The next thing planned today: a timed task, or a time-blocking schedule; otherwise an invitation to plan. */
@Composable
private fun PlanCard(d: LifeData, schedules: List<BlockSchedule>, onOpen: () -> Unit) {
    val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
    val task = d.tasksFor(d.today).filter { !d.isTaskDone(it, d.today) && it.dueMin != null }.minByOrNull { if (it.dueMin!! >= nowMin) it.dueMin else it.dueMin + 2000 }
    val wd = java.time.LocalDate.now().dayOfWeek.value
    val sched = schedules.filter { it.enabled && wd in it.days && (it.endMin > nowMin || it.endMin <= it.startMin) }.minByOrNull { it.startMin }
    val (title, time) = when {
        task != null -> task.title to fmt(task.dueMin!!)
        sched != null -> sched.name to "${fmt(sched.startMin)} – ${fmt(sched.endMin)}"
        else -> "Plan your day" to "Add a task or a schedule"
    }
    Row(
        Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(Color.White)
            .clickable(role = Role.Button, onClick = onOpen).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFEFF3FF)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.CalendarMonth, null, tint = Color(0xFF3B5BDB), modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Schedule, null, tint = Color(0xFF3B5BDB), modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(time, color = Color(0xFF4B5070), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            }
        }
        Spacer(Modifier.width(6.dp))
        Row(Modifier.clip(CircleShape).background(Color(0xFFE3F3DC)).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("View Plan", color = Color(0xFF1F7A12), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color(0xFF1F7A12), modifier = Modifier.size(18.dp))
        }
    }
}

private fun fmt(min: Int): String {
    val h = (min / 60) % 24; val m = min % 60
    return "%d:%02d %s".format(if (h % 12 == 0) 12 else h % 12, m, if (h < 12) "AM" else "PM")
}

/** Focus, learning, mindfulness and fitness minutes today against yesterday (recorded only). */
@Composable
private fun ProgressCard(d: LifeData, onOpen: () -> Unit) {
    val kinds = setOf(ActivityKind.FOCUS, ActivityKind.LEARNING, ActivityKind.READING, ActivityKind.MEDITATION, ActivityKind.BREATHING, ActivityKind.WORKOUT)
    val today = d.minutesByDay(kinds, d.today, d.today)[d.today] ?: 0
    val yesterday = d.minutesByDay(kinds, d.today - 1, d.today - 1)[d.today - 1] ?: 0
    val goal = (d.prefs.focusTarget + d.prefs.learningTarget + d.prefs.wellbeingTarget).coerceAtLeast(1)
    Box(
        Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1C2A3C), Color(0xFF2E4057)), start = Offset.Zero, end = Offset(900f, 300f))),
    ) {
    Image(painterResource(R.drawable.home_stupa), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop, alignment = androidx.compose.ui.BiasAlignment(0.6f, 0f))
    Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to Color(0xFF1C2A3C).copy(alpha = 0.92f), 0.45f to Color(0xFF1C2A3C).copy(alpha = 0.62f), 1f to Color(0xFF1C2A3C).copy(alpha = 0.35f))))
    Column(
        Modifier.fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.TrendingUp, null, tint = Green, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Your Progress", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(if (today == 0) "Nothing recorded yet today" else "You grew ${today}m today", color = Color.White.copy(alpha = 0.88f), fontSize = 13.sp, maxLines = 1)
            }
            Row(Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("View Details", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))) {
                Box(Modifier.fillMaxWidth((today.toFloat() / goal).coerceIn(0f, 1f)).height(10.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFF8BF06A), Green))))
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text("${yesterday}m", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Yesterday", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
            }
        }
    }
}
}

// ───────────────────────── categories, tools, premium ─────────────────────────

@Composable
private fun SectionHeader(emoji: String, title: String, onAll: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(emoji, fontSize = 22.sp)
        Spacer(Modifier.width(6.dp))
        Text(title, color = Ink, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
        Row(Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onAll).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("See All", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = GreenDark)
        }
    }
}

private data class Cat(val key: String, val title: String, val photo: Int, val bg: Color, val arrow: Color)

@Composable
private fun Categories(nav: HomeNav) {
    val cats = listOf(
        Cat("relationships", "Family\nGuidance", R.drawable.home_family, Color(0xFFF5B98A), Color(0xFFE08A4B)),
        Cat("fitness", "Health\nGuidance", R.drawable.home_health, Color(0xFFA6DFE1), Color(0xFF2BA7B0)),
        Cat("money", "Financial", R.drawable.home_money, Color(0xFFFDDB9D), Color(0xFFE59A12)),
        Cat("career", "Career", R.drawable.home_career, Color(0xFF9CC8FC), Color(0xFF2F6FD6)),
        Cat("goals", "Life Goals", R.drawable.home_goals, Color(0xFFC9C2F2), Color(0xFF6D5BD0)),
    )
    // five cards fill the width exactly like the design; the community card follows when scrolled
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 8.dp
        val w = (maxWidth - gap * 4) / 5
        val h = w * 1.38f
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(gap)) {
            cats.forEach { c ->
                Box(
                    Modifier.width(w).height(h).shadow(4.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
                        .background(Brush.verticalGradient(listOf(c.bg.copy(alpha = 0.75f), c.bg)))
                        .clickable(role = Role.Button) { nav.category(c.key) },
                ) {
                    Image(painterResource(c.photo), null, Modifier.fillMaxWidth().height(h * 0.62f), contentScale = ContentScale.Crop)
                    // the picture melts into the card colour, as in the design
                    Box(Modifier.fillMaxWidth().height(h * 0.62f).background(Brush.verticalGradient(0.7f to Color.Transparent, 1f to c.bg)))
                    Text(c.title, color = Ink, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 3.dp, end = 3.dp, bottom = 16.dp))
                    Box(Modifier.align(Alignment.BottomEnd).padding(end = 5.dp, bottom = 4.dp).size(15.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.arrow, modifier = Modifier.size(13.dp))
                    }
                }
            }
            // the community moved off the home page; it lives here and in Reels
            Column(
                Modifier.width(w).height(h).shadow(4.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFFE9D5FF), Color(0xFFC4B5FD)))).clickable(role = Role.Button, onClick = nav.community)
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Rounded.Groups, null, tint = Color(0xFF6D28D9), modifier = Modifier.size(36.dp).padding(top = 6.dp))
                Text("Community", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun QuickTools(nav: HomeNav) {
    data class Tool(val title: String, val icon: ImageVector, val tint: Color, val bg: Color, val go: () -> Unit)
    val tools = listOf(
        Tool("Block\nApps", Icons.Rounded.Shield, Color(0xFF16A34A), Color(0xFFF0FAF2), nav.blockApps),
        Tool("Block\nWebsites", Icons.Rounded.Language, Color(0xFF2563EB), Color(0xFFF0F4FF), nav.blockWebsites),
        Tool("YouTube\nShorts", Icons.Rounded.SmartDisplay, Color(0xFFDC2626), Color(0xFFFFF3F3), nav.shorts),
        Tool("Block\nImages", Icons.Rounded.PhotoLibrary, Color(0xFF7C3AED), Color(0xFFF5F0FF), nav.blockImages),
        Tool("More\nTools", Icons.Rounded.Widgets, Color(0xFF2563EB), Color(0xFFF2F5FF), nav.moreTools),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tools.forEach { t ->
            Column(
                Modifier.weight(1f).shadow(3.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(t.bg)
                    .clickable(role = Role.Button, onClick = t.go).padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(t.icon, null, tint = t.tint, modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(4.dp))
                Text(t.title, color = Color(0xFF1E3A8A), fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@Composable
private fun PremiumBanner(onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().padding(bottom = 18.dp).height(76.dp).shadow(6.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF16305E), Color(0xFF1F3F7A)))).clickable(role = Role.Button, onClick = onClick),
    ) {
        Image(painterResource(R.drawable.home_banner), null, Modifier.width(110.dp).fillMaxHeight(), contentScale = ContentScale.Crop)
        Box(Modifier.width(140.dp).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF16305E)))))
        Row(Modifier.fillMaxSize().padding(start = 92.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Upgrade to Premium", color = Color(0xFFFFC83D), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Text("Unlock more powerful features", color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp, maxLines = 2, lineHeight = 13.sp)
            }
            Row(Modifier.clip(CircleShape).background(Color(0xFFFFC83D)).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Go Premium", color = Ink, fontSize = 12.sp, maxLines = 1, fontWeight = FontWeight.Bold)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Ink, modifier = Modifier.size(16.dp))
            }
        }
    }
}

