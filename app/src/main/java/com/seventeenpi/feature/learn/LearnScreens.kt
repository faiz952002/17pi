package com.seventeenpi.feature.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.data.db.LearnProfileEntity
import com.seventeenpi.engine.learn.Chapter
import com.seventeenpi.engine.learn.Course
import com.seventeenpi.engine.learn.Learning
import com.seventeenpi.ui.components.Bright
import com.seventeenpi.ui.components.BrightBackground
import com.seventeenpi.ui.components.PillButton
import com.seventeenpi.ui.components.WhiteCard

data class LearnNav(
    val back: () -> Unit,
    val course: (String) -> Unit,
    val read: (String, String) -> Unit,
    val quiz: (String, String) -> Unit,
    val exam: (String) -> Unit,
    val project: (String) -> Unit,
    val certificate: (String) -> Unit,
    val profile: () -> Unit,
    val search: (String) -> Unit,
)

val CATEGORIES = listOf("Technology & Digital Skills", "Communication & Knowledge", "Career & Business", "Creative & Practical Skills")
private fun shortCat(c: String) = when (c) {
    "Technology & Digital Skills" -> "Technology"
    "Communication & Knowledge" -> "Communication"
    "Career & Business" -> "Career & Business"
    "Creative & Practical Skills" -> "Creative"
    else -> c
}

@Composable
fun LearnTopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
        Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        actions()
    }
}

@Composable
fun LoadingOrError(ui: LearnUi, retry: () -> Unit, content: @Composable () -> Unit) {
    when {
        ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
        ui.error != null -> Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(ui.error, color = Color.White, fontSize = 16.sp)
            Spacer(Modifier.height(12.dp))
            PillButton("Try again", onClick = retry)
        }
        else -> content()
    }
}

/** Learn New Skills home: search, categories, progress, continue, featured, recommended, recent, all skills. */
@Composable
fun LibraryScreen(ui: LearnUi, vm: LearnViewModel, nav: LearnNav) {
    var query by rememberSaveable { mutableStateOf("") }
    var cat by rememberSaveable { mutableStateOf<String?>(null) }
    BrightBackground {
        Column(Modifier.fillMaxSize()) {
            LearnTopBar("Learn New Skills", nav.back) {
                IconButton(onClick = nav.profile) { Icon(Icons.Rounded.Tune, "My learning preferences", tint = Color.White) }
            }
            LoadingOrError(ui, { vm.load() }) {
                val filtered = Learning.searchCourses(ui.courses, query).filter { cat == null || it.category == cat }
                val browsing = query.isBlank() && cat == null
                LazyColumn(Modifier.fillMaxSize().testTag("learn_list"), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    item {
                        Text("Learn Today. Grow Every Day.", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                            placeholder = { Text("Search skills") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            shape = RoundedCornerShape(50),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                                focusedTextColor = Bright.Ink, unfocusedTextColor = Bright.Ink, focusedBorderColor = Bright.Blue, unfocusedBorderColor = Color.Transparent,
                            ),
                        )
                        Spacer(Modifier.height(10.dp))
                        HorizontalRow {
                            Chip("All", cat == null) { cat = null }
                            CATEGORIES.forEach { c -> Chip(shortCat(c), cat == c) { cat = if (cat == c) null else c } }
                        }
                    }
                    if (browsing) {
                        item { ProgressSummary(ui, nav.profile) }
                        if (!ui.hasProfile) item {
                            WhiteCard(Modifier.fillMaxWidth(), color = Bright.Lavender, onClick = nav.profile) {
                                Text("Tell us your goal", color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("Pick your level, goal and daily time to get courses recommended for you.", color = Bright.InkMuted, fontSize = 13.sp)
                            }
                        }
                        if (ui.continueLearning.isNotEmpty()) item {
                            SectionTitle("Continue Learning"); Spacer(Modifier.height(8.dp))
                            HorizontalRow { ui.continueLearning.forEach { c -> ContinueCard(c, ui) { ui.resumeChapter(c)?.let { nav.read(c.id, it) } ?: nav.course(c.id) } } }
                        }
                        item {
                            SectionTitle("Featured Courses"); Spacer(Modifier.height(8.dp))
                            HorizontalRow { ui.courses.filter { it.featured }.forEach { c -> FeaturedCard(c, ui) { nav.course(c.id) } } }
                        }
                        if (ui.hasProfile && ui.recommended.isNotEmpty()) item {
                            SectionTitle("Recommended for You"); Spacer(Modifier.height(8.dp))
                            HorizontalRow { ui.recommended.forEach { c -> SmallCard(c, ui) { nav.course(c.id) } } }
                        }
                        if (ui.recent.isNotEmpty()) item {
                            SectionTitle("Recently Viewed"); Spacer(Modifier.height(8.dp))
                            HorizontalRow { ui.recent.forEach { c -> SmallCard(c, ui) { nav.course(c.id) } } }
                        }
                        item { SectionTitle("All ${ui.courses.size} Skills") }
                    } else {
                        item { Text("${filtered.size} result${if (filtered.size == 1) "" else "s"}", color = Color.White.copy(alpha = 0.8f)) }
                        if (filtered.isEmpty()) item {
                            WhiteCard(Modifier.fillMaxWidth()) { Text("No skill matches \"$query\". Try another word, like \"money\" or \"design\".", color = Bright.InkMuted) }
                        }
                    }
                    items((if (browsing) ui.courses else filtered).chunked(2)) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { c -> SkillCard(c, ui, Modifier.weight(1f), { nav.course(c.id) }) }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressSummary(ui: LearnUi, onGoal: () -> Unit) {
    val goal = ui.profile.dailyMinutes
    WhiteCard(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp), onClick = onGoal) {
        Text("Learning Progress", color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat(Icons.Rounded.LocalFireDepartment, Bright.Orange, "${ui.streak} day${if (ui.streak == 1) "" else "s"}", "Streak")
            Stat(Icons.Rounded.CheckCircle, Bright.Green, ui.chaptersDone.toString(), "Chapters done")
            Stat(Icons.Rounded.EmojiEvents, Color(0xFFF5B301), ui.courseStates.values.count { it.certificateAt != null }.toString(), "Certificates")
        }
        Spacer(Modifier.height(12.dp))
        Text("Today: ${ui.todayMinutes} of $goal min", color = Bright.InkMuted, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        ProgressBarLine(if (goal > 0) ui.todayMinutes * 100 / goal else 0, Bright.Blue)
    }
}

@Composable
private fun Stat(icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = color, modifier = Modifier.size(26.dp))
        Text(value, color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(label, color = Bright.InkMuted, fontSize = 12.sp)
    }
}

@Composable
private fun SkillCard(c: Course, ui: LearnUi, modifier: Modifier, onClick: () -> Unit) {
    val p = ui.progress(c)
    WhiteCard(modifier, padding = PaddingValues(10.dp), onClick = onClick) {
        CourseCover(c, 96.dp, corner = 16.dp)
        Spacer(Modifier.height(8.dp))
        Text(c.title, color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 2, lineHeight = 18.sp)
        Text(c.summary, color = Bright.InkMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
        Spacer(Modifier.height(6.dp))
        Text("${c.level} · ${c.hours} h · ${c.chapters.size} chapters", color = c.accent(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(Modifier.height(8.dp))
        if (p > 0) { ProgressBarLine(p, c.accent()); Spacer(Modifier.height(8.dp)) }
        Text(if (p == 0) "Start Learning" else if (p == 100) "Completed ✓" else "Continue · $p%", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(c.accent()).padding(vertical = 8.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun FeaturedCard(c: Course, ui: LearnUi, onClick: () -> Unit) {
    WhiteCard(Modifier.width(290.dp), padding = PaddingValues(10.dp), onClick = onClick) {
        CourseCover(c, 140.dp, corner = 16.dp, showTitle = true)
        Spacer(Modifier.height(8.dp))
        Text(c.summary, color = Bright.InkMuted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { InfoChip(c.level, c.accent()); InfoChip("${c.hours} h", c.accent()); InfoChip("${ui.progress(c)}%", c.accent()) }
    }
}

@Composable
private fun SmallCard(c: Course, ui: LearnUi, onClick: () -> Unit) {
    WhiteCard(Modifier.width(170.dp), padding = PaddingValues(8.dp), onClick = onClick) {
        CourseCover(c, 80.dp, corner = 14.dp)
        Spacer(Modifier.height(6.dp))
        Text(c.title, color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${ui.progress(c)}% done", color = Bright.InkMuted, fontSize = 12.sp)
    }
}

@Composable
private fun ContinueCard(c: Course, ui: LearnUi, onClick: () -> Unit) {
    val ch = ui.resumeChapter(c)?.let { c.chapter(it) }
    WhiteCard(Modifier.width(260.dp), padding = PaddingValues(10.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp)) { CourseCover(c, 56.dp, corner = 14.dp) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(c.title, color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(ch?.title ?: "", color = Bright.InkMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                ProgressBarLine(ui.progress(c), c.accent())
            }
        }
    }
}

/** One course: cover, introduction, what you will learn, chapters by part, exam, project, certificate. */
@Composable
fun CourseScreen(ui: LearnUi, vm: LearnViewModel, courseId: String, nav: LearnNav) {
    BrightBackground {
        Column(Modifier.fillMaxSize()) {
            val c = ui.course(courseId)
            LearnTopBar(c?.title ?: "Course", nav.back) {
                if (c != null) IconButton(onClick = { nav.search(c.id) }) { Icon(Icons.Rounded.Search, "Search inside this course", tint = Color.White) }
            }
            LoadingOrError(ui, { vm.load() }) {
                if (c == null) { Text("This course was not found.", color = Color.White, modifier = Modifier.padding(16.dp)); return@LoadingOrError }
                val p = ui.progress(c)
                val cert = ui.certificate(c)
                val done = ui.completed(c.id)
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    item { CourseCover(c, 200.dp, showTitle = true) }
                    item {
                        WhiteCard(Modifier.fillMaxWidth()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                InfoChip(c.level, c.accent()); InfoChip("${c.hours} hours", c.accent()); InfoChip("${c.chapters.size} chapters", c.accent())
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(c.summary, color = Bright.Ink, fontSize = 15.sp, lineHeight = 21.sp)
                            Spacer(Modifier.height(12.dp))
                            if (p > 0) { Text("Course progress: $p%", color = Bright.InkMuted, fontSize = 13.sp); Spacer(Modifier.height(4.dp)); ProgressBarLine(p, c.accent()); Spacer(Modifier.height(12.dp)) }
                            val resume = ui.resumeChapter(c)
                            PillButton(if (p == 0) "Start Course" else "Continue Reading", c.accent(), icon = Icons.AutoMirrored.Rounded.ArrowForward) {
                                resume?.let { nav.read(c.id, it) }
                            }
                        }
                    }
                    item { Section("Introduction") { c.introduction.forEach { BookBlock(it, false, c.accent()) {} } } }
                    item { ListSection("What you will learn", c.bullets("What you will learn"), c.accent()) }
                    item { ListSection("Who should learn this?", c.bullets("Who should learn this"), c.accent()) }
                    item { ListSection("Skills you will gain", c.bullets("Skills you will gain"), c.accent()) }
                    c.chapters.groupBy { it.part }.toSortedMap().forEach { (_, chs) ->
                        item { SectionTitle(chs.first().partName) }
                        items(chs, key = { it.id }) { ch -> ChapterRow(c, ch, ui, ch.id in done) { nav.read(c.id, ch.id) } }
                    }
                    item { SectionTitle("Finish the course") }
                    item {
                        ActionRow(Icons.Rounded.Quiz, "Final examination", ui.courseStates[c.id]?.examBest?.let { "Best score: $it% (pass: ${Learning.PASS_PERCENT}%)" } ?: "${c.finalExam().size} questions from every chapter", c.accent()) { nav.exam(c.id) }
                    }
                    item {
                        ActionRow(Icons.Rounded.Construction, "Practical project", if (ui.courseStates[c.id]?.projectDoneAt != null) "Submitted ✓" else "Use what you learned on a real task", c.accent()) { nav.project(c.id) }
                    }
                    item {
                        ActionRow(if (cert.eligible) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock, "Certificate", if (cert.eligible) "Ready — open your certificate" else cert.missing.first(), c.accent()) { nav.certificate(c.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    WhiteCard(Modifier.fillMaxWidth()) {
        Text(title, color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun ListSection(title: String, items: List<String>, accent: Color) {
    if (items.isEmpty()) return
    Section(title) {
        items.forEach { Row(Modifier.padding(vertical = 3.dp)) { Icon(Icons.Rounded.CheckCircle, null, tint = accent, modifier = Modifier.size(18.dp).padding(top = 2.dp)); Spacer(Modifier.width(8.dp)); Text(inline(it), color = Bright.Ink, fontSize = 15.sp, lineHeight = 21.sp) } }
    }
}

@Composable
private fun ChapterRow(c: Course, ch: Chapter, ui: LearnUi, done: Boolean, onClick: () -> Unit) {
    val s = ui.chapterState(c.id, ch.id)
    WhiteCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, if (done) "Completed" else "Not completed",
                tint = if (done) Bright.Green else Color(0xFF9CA3AF), modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Chapter ${c.chapters.indexOf(ch) + 1}", color = c.accent(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(ch.title, color = Bright.Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
                Text("${ch.minutes} min read · ${ch.quiz.size}-question quiz" + (s?.bestQuiz?.let { " · best $it%" } ?: ""), color = Bright.InkMuted, fontSize = 12.sp)
            }
            if (s?.bookmarked == true) Icon(Icons.Rounded.Bookmark, "Bookmarked", tint = Bright.Orange)
        }
    }
}

@Composable
private fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, accent: Color, onClick: () -> Unit) {
    WhiteCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = accent) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(subtitle, color = Bright.InkMuted, fontSize = 13.sp)
            }
        }
    }
}

/** Search inside one course. */
@Composable
fun CourseSearchScreen(ui: LearnUi, courseId: String, nav: LearnNav) {
    var q by rememberSaveable { mutableStateOf("") }
    BrightBackground {
        Column(Modifier.fillMaxSize()) {
            val c = ui.course(courseId)
            LearnTopBar("Search in ${c?.title ?: "course"}", nav.back)
            if (c == null) return@Column
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true, placeholder = { Text("Type a word, e.g. budget") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) }, shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White, focusedTextColor = Bright.Ink, unfocusedTextColor = Bright.Ink))
            val hits = Learning.searchInCourse(c, q)
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (q.length >= 2 && hits.isEmpty()) item { Text("Nothing found for \"$q\".", color = Color.White) }
                items(hits) { h ->
                    WhiteCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp), onClick = { h.chapter?.let { nav.read(c.id, it.id) } }) {
                        Text(h.chapter?.title ?: "", color = Bright.Ink, fontWeight = FontWeight.Bold)
                        Text(h.snippet, color = Bright.InkMuted, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/** Level, goal and daily time (used for recommendations and the daily goal). Name for certificates. */
@Composable
fun LearnProfileScreen(ui: LearnUi, vm: LearnViewModel, nav: LearnNav) {
    var level by remember(ui.profile) { mutableStateOf(ui.profile.level) }
    var goal by remember(ui.profile) { mutableStateOf(ui.profile.goal) }
    var minutes by remember(ui.profile) { mutableStateOf(ui.profile.dailyMinutes) }
    var name by remember(ui.profile) { mutableStateOf(ui.profile.name) }
    var saved by remember { mutableStateOf(false) }
    BrightBackground {
        Column(Modifier.fillMaxSize()) {
            LearnTopBar("My learning", nav.back)
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Text("Your current level", color = Bright.Ink, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Options(listOf("Beginner", "Intermediate", "Advanced"), level) { level = it; saved = false }
                    }
                }
                item {
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Text("Your learning goal", color = Bright.Ink, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Options(Learning.GOALS.keys.toList(), goal) { goal = it; saved = false }
                    }
                }
                item {
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Text("Time you can learn each day", color = Bright.Ink, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Options(listOf("10", "15", "30", "60"), minutes.toString(), suffix = " min") { minutes = it.toInt(); saved = false }
                    }
                }
                item {
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Text("Name on certificates (optional)", color = Bright.Ink, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(name, { name = it.take(60); saved = false }, Modifier.fillMaxWidth(), singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Bright.Ink, unfocusedTextColor = Bright.Ink))
                        Text("Stays on this phone.", color = Bright.InkMuted, fontSize = 12.sp)
                    }
                }
                item {
                    PillButton(if (saved) "Saved ✓" else "Save", Bright.Blue) {
                        vm.saveProfile(LearnProfileEntity(level = level, goal = goal, dailyMinutes = minutes, name = name.trim())); saved = true
                    }
                }
            }
        }
    }
}

@Composable
private fun Options(options: List<String>, selected: String, suffix: String = "", onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o ->
            val on = o == selected
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) Bright.BlueTint else Color(0xFFF3F4F6))
                    .clickable(role = Role.RadioButton) { onSelect(o) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (on) Bright.Blue else Color(0xFF9CA3AF))
                Spacer(Modifier.width(10.dp))
                Text(o + suffix, color = Bright.Ink, fontSize = 15.sp)
            }
        }
    }
}
