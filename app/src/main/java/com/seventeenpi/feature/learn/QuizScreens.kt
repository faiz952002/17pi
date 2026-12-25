package com.seventeenpi.feature.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.engine.learn.Learning
import com.seventeenpi.engine.learn.Question
import com.seventeenpi.ui.components.Bright
import com.seventeenpi.ui.components.BrightBackground
import com.seventeenpi.ui.components.PillButton
import com.seventeenpi.ui.components.WhiteCard
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Chapter quiz (5–10 questions) or final exam. Answers are checked only after every question is answered. */
@Composable
fun QuizScreen(ui: LearnUi, courseId: String, chapterId: String?, nav: LearnNav, onResult: (Int) -> Unit, onNextChapter: ((String) -> Unit)? = null) {
    val c = ui.course(courseId)
    val questions: List<Question> = remember(c, chapterId) {
        if (c == null) emptyList() else if (chapterId == null) c.finalExam() else c.chapter(chapterId)?.quiz.orEmpty()
    }
    val title = if (chapterId == null) "Final examination" else "Chapter quiz"
    val answers = remember(questions) { mutableStateListOf<Int?>().apply { repeat(questions.size) { add(null) } } }
    var submitted by remember(questions) { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    BrightBackground {
        Column(Modifier.fillMaxSize()) {
            LearnTopBar("$title — ${c?.title ?: ""}", nav.back)
            if (c == null || questions.isEmpty()) { Text("No questions found.", color = Color.White, modifier = Modifier.padding(16.dp)); return@Column }
            val score = Learning.score(questions, answers)
            LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (submitted) item {
                    WhiteCard(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, color = if (score.passed) Bright.GreenTint else Bright.YellowTint) {
                        Text("Your score: ${score.correct} of ${score.total} (${score.percent}%)", color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        Text(if (score.passed) "Passed! Well done." else "Not passed yet (${Learning.PASS_PERCENT}% needed). Read the explanations below and try again.", color = Bright.InkMuted)
                    }
                } else item {
                    Text("${questions.size} questions · pass mark ${Learning.PASS_PERCENT}%", color = Color.White.copy(alpha = 0.85f))
                }
                itemsIndexed(questions) { qi, q ->
                    WhiteCard(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp)) {
                        Text("${qi + 1}. ${q.prompt}", color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp)
                        Spacer(Modifier.height(8.dp))
                        q.options.forEachIndexed { oi, o ->
                            val chosen = answers[qi] == oi
                            val showRight = submitted && oi == q.correct
                            val showWrong = submitted && chosen && oi != q.correct
                            val bg = when { showRight -> Bright.GreenTint; showWrong -> Bright.RedTint; chosen -> Bright.BlueTint; else -> Color(0xFFF3F4F6) }
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp)).background(bg)
                                    .clickable(enabled = !submitted, role = Role.RadioButton) { answers[qi] = oi; error = "" }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    when { showRight -> Icons.Rounded.CheckCircle; showWrong -> Icons.Rounded.Cancel; chosen -> Icons.Rounded.CheckCircle; else -> Icons.Rounded.RadioButtonUnchecked }, null,
                                    tint = when { showRight -> Bright.Green; showWrong -> Bright.Red; chosen -> Bright.Blue; else -> Color(0xFF9CA3AF) },
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(inline(o), color = Bright.Ink, fontSize = 15.sp, lineHeight = 20.sp)
                            }
                        }
                        if (submitted && q.explanation.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(inline("**Why:** " + q.explanation), color = Bright.InkMuted, fontSize = 14.sp, lineHeight = 20.sp)
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().background(Color.White).padding(12.dp)) {
                Text(error, color = Bright.Red, fontSize = 13.sp, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!submitted) {
                        PillButton("Submit answers", c.accent()) {
                            val missing = answers.indexOfFirst { it == null }
                            if (missing >= 0) {
                                error = "Answer question ${missing + 1} first (${answers.count { it == null }} left)."
                                scope.launch { list.animateScrollToItem(missing + 1) }
                            } else { submitted = true; onResult(Learning.score(questions, answers).percent); scope.launch { list.animateScrollToItem(0) } }
                        }
                    } else {
                        PillButton("Try again", Color(0xFF6B7280)) { for (i in answers.indices) answers[i] = null; submitted = false }
                        val next = chapterId?.let { c.next(it) }
                        if (onNextChapter != null && next != null && score.passed) PillButton("Next chapter", c.accent()) { onNextChapter(next.id) }
                        else PillButton("Back to course", c.accent()) { nav.course(c.id) }
                    }
                }
            }
        }
    }
}

/** Practical project: the brief from the course, the user's own write-up, submit. */
@Composable
fun ProjectScreen(ui: LearnUi, vm: LearnViewModel, courseId: String, nav: LearnNav) {
    val c = ui.course(courseId)
    val s = ui.courseStates[courseId]
    var text by remember(s?.projectText) { mutableStateOf(s?.projectText.orEmpty()) }
    var msg by remember { mutableStateOf("") }
    BrightBackground {
        Column(Modifier.fillMaxSize()) {
            LearnTopBar("Practical project", nav.back)
            if (c == null) return@Column
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Text(c.title, color = c.accent(), fontWeight = FontWeight.SemiBold)
                        c.project.forEach { BookBlock(it, false, c.accent()) {} }
                    }
                }
                item {
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Text("Your work", color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Describe what you did, what you learned and what you would improve. You can paste a link to your work.", color = Bright.InkMuted, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(text, { text = it.take(10000); msg = "" }, Modifier.fillMaxWidth().heightIn(min = 200.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Bright.Ink, unfocusedTextColor = Bright.Ink))
                        Text(msg, color = if (msg.startsWith("Write")) Bright.Red else Bright.Green, fontSize = 13.sp, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PillButton("Save draft", Color(0xFF6B7280)) { vm.saveProject(c.id, text, false); msg = "Draft saved." }
                            PillButton(if (s?.projectDoneAt != null) "Update submission" else "Submit project", c.accent()) {
                                if (text.trim().length < 150) msg = "Write at least 150 characters about your project (now ${text.trim().length})."
                                else { vm.saveProject(c.id, text, true); msg = "Project submitted ✓" }
                            }
                        }
                        Text("Your project stays on this phone. It is your own record of real practice.", color = Bright.InkMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

/** Certificate: only after all chapters, a passed final exam and a submitted project. */
@Composable
fun CertificateScreen(ui: LearnUi, vm: LearnViewModel, courseId: String, nav: LearnNav) {
    val c = ui.course(courseId)
    BrightBackground {
        Column(Modifier.fillMaxSize()) {
            LearnTopBar("Certificate", nav.back)
            if (c == null) return@Column
            val check = ui.certificate(c)
            val s = ui.courseStates[courseId]
            LaunchedEffect(check.eligible) { if (check.eligible) vm.issueCertificate(c.id) }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!check.eligible) {
                    item {
                        WhiteCard(Modifier.fillMaxWidth()) {
                            Text("Not yet — keep going!", color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("A certificate is given only when you have really finished the course:", color = Bright.InkMuted)
                            Spacer(Modifier.height(8.dp))
                            check.missing.forEach { Row(Modifier.padding(vertical = 3.dp)) { Icon(Icons.Rounded.RadioButtonUnchecked, null, tint = Bright.Orange, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(it, color = Bright.Ink) } }
                        }
                    }
                } else {
                    item {
                        val parts = c.chapters.map { it.partName }.distinct()
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFFFFFCF5))
                                .border(3.dp, c.accent(), RoundedCornerShape(20.dp)).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.EmojiEvents, null, tint = Color(0xFFF5B301), modifier = Modifier.size(56.dp))
                            Text("CERTIFICATE OF COMPLETION", color = c.accent(), fontWeight = FontWeight.Bold, letterSpacing = 2.sp, fontSize = 13.sp)
                            Text("This certifies that", color = Paper.Muted, fontFamily = FontFamily.Serif)
                            Text(ui.profile.name.ifBlank { "17π learner" }, color = Paper.Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center)
                            Text("has completed", color = Paper.Muted, fontFamily = FontFamily.Serif)
                            Text(c.title, color = Paper.Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text(parts.joinToString(", "), color = Paper.Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                            Text("${c.chapters.size} chapters · final exam ${s?.examBest ?: 0}% · practical project submitted", color = Paper.Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                            Text("Issued ${DateFormat.getDateInstance().format(Date(s?.certificateAt ?: System.currentTimeMillis()))} by 17π", color = Paper.Muted, fontSize = 13.sp)
                            Text("ID ${(c.id + (s?.certificateAt ?: 0)).hashCode().toUInt().toString(16).uppercase()}", color = Paper.Muted, fontSize = 11.sp)
                        }
                    }
                    item {
                        Text("This certificate records your own learning in the 17π app. It is not an official qualification.", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                    }
                    if (ui.profile.name.isBlank()) item { PillButton("Add your name", Bright.Blue) { nav.profile() } }
                }
            }
        }
    }
}
