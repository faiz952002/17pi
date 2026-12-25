package com.seventeenpi.data.repositories

import android.content.Context
import com.seventeenpi.data.db.ActivityKind
import com.seventeenpi.data.db.ChapterStateEntity
import com.seventeenpi.data.db.CourseStateEntity
import com.seventeenpi.data.db.LearnDatabase
import com.seventeenpi.data.db.LearnDayEntity
import com.seventeenpi.data.db.LearnProfileEntity
import com.seventeenpi.engine.learn.Course
import com.seventeenpi.engine.learn.CourseParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Course text from the app's assets (offline) + the user's own progress (Room). */
class LearnRepository(private val context: Context, private val db: LearnDatabase, private val growth: GrowthRepository) {
    private val dao = db.dao()
    private val lock = Mutex()
    @Volatile private var cache: List<Course>? = null

    /** All courses, parsed once. A broken course file is skipped (and caught by the content test in CI). */
    suspend fun courses(): List<Course> = cache ?: lock.withLock {
        cache ?: withContext(Dispatchers.IO) {
            val am = context.assets
            val ids = am.open("learn/index.txt").bufferedReader().readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
            ids.mapNotNull { id ->
                runCatching {
                    val files = am.list("learn/$id").orEmpty().filter { it.endsWith(".md") && it != "course.md" }
                    CourseParser.parseCourse(
                        id,
                        am.open("learn/$id/course.md").bufferedReader().readText(),
                        files.map { f -> f to am.open("learn/$id/$f").bufferedReader().readText() },
                    )
                }.getOrNull()
            }
        }.also { cache = it }
    }

    val chapterStates = dao.chapters()
    val courseStates = dao.courses()
    val days = dao.days()
    val profile = dao.profile()

    private suspend fun chapter(c: String, ch: String) = dao.chapter(c, ch) ?: ChapterStateEntity(c, ch)
    private suspend fun course(c: String) = dao.course(c) ?: CourseStateEntity(c)

    suspend fun opened(courseId: String, chapterId: String?) {
        val now = System.currentTimeMillis()
        dao.putCourse(course(courseId).let { it.copy(lastOpened = now, lastChapterId = chapterId ?: it.lastChapterId) })
        if (chapterId != null) dao.putChapter(chapter(courseId, chapterId).copy(lastOpened = now))
    }

    suspend fun savePosition(courseId: String, chapterId: String, position: Int) =
        dao.putChapter(chapter(courseId, chapterId).copy(position = position.coerceAtLeast(0)))

    suspend fun setCompleted(courseId: String, chapterId: String, done: Boolean) =
        dao.putChapter(chapter(courseId, chapterId).copy(completedAt = if (done) System.currentTimeMillis() else null))

    suspend fun setBookmarked(courseId: String, chapterId: String, on: Boolean) =
        dao.putChapter(chapter(courseId, chapterId).copy(bookmarked = on))

    suspend fun setNote(courseId: String, chapterId: String, note: String) =
        dao.putChapter(chapter(courseId, chapterId).copy(note = note.take(5000)))

    suspend fun toggleHighlight(courseId: String, chapterId: String, block: Int) {
        val s = chapter(courseId, chapterId)
        val set = s.highlights.split(',').mapNotNull { it.toIntOrNull() }.toMutableSet()
        if (!set.add(block)) set.remove(block)
        dao.putChapter(s.copy(highlights = set.sorted().joinToString(",")))
    }

    suspend fun quizResult(courseId: String, chapterId: String, percent: Int) {
        val s = chapter(courseId, chapterId)
        dao.putChapter(s.copy(bestQuiz = maxOf(s.bestQuiz ?: 0, percent)))
    }

    suspend fun examResult(courseId: String, percent: Int) {
        val s = course(courseId)
        dao.putCourse(s.copy(examBest = maxOf(s.examBest ?: 0, percent)))
    }

    suspend fun saveProject(courseId: String, text: String, submit: Boolean) {
        val s = course(courseId)
        dao.putCourse(s.copy(projectText = text.take(10000), projectDoneAt = if (submit) System.currentTimeMillis() else s.projectDoneAt))
    }

    suspend fun issueCertificate(courseId: String) {
        val s = course(courseId)
        if (s.certificateAt == null) dao.putCourse(s.copy(certificateAt = System.currentTimeMillis()))
    }

    /** Reading time: counted per day for the streak and daily goal, and added to Personal Development. */
    suspend fun addReadingMinutes(minutes: Int, courseTitle: String) {
        if (minutes <= 0) return
        val today = LocalDate.now().toEpochDay()
        val d = dao.day(today)
        dao.putDay(LearnDayEntity(today, (d?.minutes ?: 0) + minutes))
        growth.logActivity(ActivityKind.LEARNING, minutes, courseTitle)
    }

    suspend fun saveProfile(p: LearnProfileEntity) = dao.putProfile(p.copy(id = 1, name = p.name.take(60)))

    suspend fun clear() { dao.clearChapters(); dao.clearCourses(); dao.clearDays(); dao.clearProfile() }
}
