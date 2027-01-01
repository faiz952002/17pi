package com.seventeenpi.feature.growth.life

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.seventeenpi.core.common.DevProgress
import com.seventeenpi.core.common.StudyMode
import com.seventeenpi.engine.growth.DevAreas
import com.seventeenpi.engine.growth.LifeContent
import com.seventeenpi.engine.growth.RichLesson
import com.seventeenpi.feature.growth.LIFE_CARDS
import com.seventeenpi.feature.growth.NeonPage
import com.seventeenpi.ui.components.Neon
import com.seventeenpi.ui.i18n.tr

/** One of the four newer areas: tip, daily challenge, lessons, values (Spiritual), books, videos and progress. */
@Composable
fun DevAreaScreen(key: String, d: LifeData, back: () -> Unit, lesson: (String) -> Unit, journal: () -> Unit) {
    val ctx = LocalContext.current
    val a = DevAreas.area(key)
    val card = LIFE_CARDS.firstOrNull { it.key == key }
    val accent = card?.c2 ?: Neon.Purple
    NeonPage(card?.title ?: a?.title ?: "Personal Development", back) {
        if (a == null) { Body("This page was not found."); return@NeonPage }
        val p by remember { DevProgress.load(ctx) }.collectAsState()
        val done = a.lessons.count { p.lessonDone(it.key) }
        Card(accent) {
            H("Your progress")
            Row {
                Stat("$done/${a.lessons.size}", "lessons done", modifier = Modifier.weight(1f))
                Stat("${p.streak(a.key, d.today)}", "challenge streak", modifier = Modifier.weight(1f))
                Stat("${(0..6).count { p.challengeDone(a.key, d.today - it) }}/7", "this week", modifier = Modifier.weight(1f))
            }
            Bar(done * 100 / a.lessons.size.coerceAtLeast(1), accent)
        }
        Card(Neon.Gold) { H("Tip of the day"); Body(tr(DevAreas.tipOf(a, d.today))) }
        Card(accent) {
            H("Today's challenge")
            CheckRow(DevAreas.challengeOf(a, d.today), p.challengeDone(a.key, d.today), color = accent) { DevProgress.setChallenge(ctx, a.key, it) }
        }
        Card(accent) {
            H("Lessons")
            a.lessons.forEach { l -> CheckRow(l.title, p.lessonDone(l.key), sub = l.short, color = accent, onCheck = { lesson(l.key) }) }
            Small("Open a lesson, read it, try the quiz and mark it completed.")
        }
        if (a.values.isNotEmpty()) Card(Neon.Green) {
            H("Values with their sources")
            a.values.forEach { v -> Body(tr(v.name)); Small(tr(v.meaning) + " — " + v.reference) }
            Small("Meanings are in simple words, not a word-for-word translation. For religious rulings, ask a qualified scholar.")
        }
        if (key == "spiritual" || key == "self") Card(Neon.Pink, onClick = journal) { H(if (key == "spiritual") "Gratitude & self-reflection journal" else "Reflection journal"); Small("Write what you are grateful for and what you learned today. Private, on this phone.") }
        Card(Neon.Blue) {
            H("Book recommendations")
            a.books.forEach { b -> Body(b.title + " — " + b.author); Small(tr(b.why)) }
        }
        Card(Neon.Rose) {
            H("Educational videos")
            Small("Opens a YouTube search for the topic (works with YouTube study mode).")
            a.videos.forEach { q -> TextAction("▶ $q", Neon.Rose) { StudyMode.search(ctx, q) } }
        }
    }
}

/** A lesson: the newer ones have explanation, examples, steps and a quiz; the older ones have points and a practice. */
@Composable
fun LessonScreen(key: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val rich = DevAreas.lesson(key)
    val old = LifeContent.lessons.firstOrNull { it.key == key }
    val p by remember { DevProgress.load(ctx) }.collectAsState()
    NeonPage(rich?.title ?: old?.title ?: "Lesson", onBack) {
        when {
            rich != null -> RichLessonBody(rich)
            old != null -> {
                Card(Neon.Purple) { old.points.forEachIndexed { i, pt -> Body("${i + 1}. $pt") } }
                Card(Neon.Gold) { H("Try this"); Body(old.practice) }
                if (old.area == "Money") Small("Education only, not financial advice.")
            }
            else -> { Body("This lesson was not found."); return@NeonPage }
        }
        val done = p.lessonDone(key)
        Card(if (done) Neon.Green else Neon.Cyan) {
            CheckRow(if (done) "Completed" else "Mark as completed", done, color = Neon.Green) { DevProgress.setLesson(ctx, key, it) }
        }
    }
}

@Composable
private fun RichLessonBody(l: RichLesson) {
    Card(Neon.Purple) { H(tr(l.short)); Body(tr(l.detail)) }
    if (l.reference.isNotBlank()) Card(Neon.Green) { H("Reference"); Small(l.reference) }
    Card(Neon.Blue) { H("Examples"); l.examples.forEach { Body("• " + tr(it)) } }
    Card(Neon.Gold) { H("Action steps"); l.steps.forEachIndexed { i, s -> Body("${i + 1}. " + tr(s)) } }
    val answers = remember(l.key) { mutableStateMapOf<Int, Int>() }
    Card(Neon.Cyan) {
        H("Quick quiz")
        l.quiz.forEachIndexed { i, q ->
            Body("${i + 1}. " + tr(q.q))
            QuizOptions(q.options, q.right, answers[i]) { answers[i] = it }
        }
        if (answers.size == l.quiz.size) H(tr("Score") + ": ${l.quiz.indices.count { answers[it] == l.quiz[it].right }} / ${l.quiz.size}")
    }
}

/** Dashboard card: lessons picked from your interests, today's challenges and goals still open. */
@Composable
internal fun ForYouCard(d: LifeData, open: (String) -> Unit) {
    val ctx = LocalContext.current
    val p by remember { DevProgress.load(ctx) }.collectAsState()
    val pool = remember { DevAreas.lessons.map { it.key to it.area } + LifeContent.lessons.map { it.key to it.area } }
    val picks = DevAreas.recommend(pool, d.prefs.interests, p.lessons.keys, d.today)
    val openGoals = d.lifeGoals.count { it.doneDay == null }
    val chToday = DevAreas.all.count { p.challengeDone(it.key, d.today) }
    Card(Color(0xFF7C3AED)) {
        H("Recommended for you")
        if (d.prefs.interests.isEmpty()) Small("Choose your interests in Personalise to get lessons picked for you.")
        picks.forEach { k ->
            val t = DevAreas.lesson(k)?.title ?: LifeContent.lessons.firstOrNull { it.key == k }?.title ?: k
            TextAction("📘 $t", Neon.Cyan) { open("lesson:$k") }
        }
        if (picks.isEmpty()) Small("You have finished every lesson. Well done!")
        Small(tr("Daily challenges done today") + ": $chToday/${DevAreas.all.size} · " + tr("lessons completed this week") + ": ${p.lessonsBetween(d.today - 6, d.today)}")
        if (openGoals > 0) TextAction(tr("Goals still open") + ": $openGoals", Neon.Gold) { open("goals") }
    }
}
