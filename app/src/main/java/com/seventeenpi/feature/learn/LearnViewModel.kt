package com.seventeenpi.feature.learn

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seventeenpi.container
import com.seventeenpi.data.db.ChapterStateEntity
import com.seventeenpi.data.db.CourseStateEntity
import com.seventeenpi.data.db.LearnProfileEntity
import com.seventeenpi.engine.learn.Course
import com.seventeenpi.engine.learn.Learning
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class LearnUi(
    val loading: Boolean = true,
    val error: String? = null,
    val courses: List<Course> = emptyList(),
    val chapters: Map<String, Map<String, ChapterStateEntity>> = emptyMap(),
    val courseStates: Map<String, CourseStateEntity> = emptyMap(),
    val days: Map<Long, Int> = emptyMap(),
    val profile: LearnProfileEntity = LearnProfileEntity(),
    val hasProfile: Boolean = false,
) {
    fun course(id: String) = courses.firstOrNull { it.id == id }
    fun chapterState(c: String, ch: String) = chapters[c]?.get(ch)
    fun completed(c: String): Set<String> = chapters[c].orEmpty().values.filter { it.completedAt != null }.map { it.chapterId }.toSet()
    fun progress(c: Course) = Learning.courseProgress(c, completed(c.id))
    val today: Long get() = LocalDate.now().toEpochDay()
    val todayMinutes: Int get() = days[today] ?: 0
    val streak: Int get() = Learning.streak(days.filterValues { it > 0 }.keys, today)
    val chaptersDone: Int get() = chapters.values.sumOf { m -> m.values.count { it.completedAt != null } }
    val continueLearning: List<Course> get() = courses
        .filter { (courseStates[it.id]?.lastOpened ?: 0) > 0 && progress(it) < 100 }
        .sortedByDescending { courseStates[it.id]?.lastOpened ?: 0 }
    val recent: List<Course> get() = courses.filter { (courseStates[it.id]?.lastOpened ?: 0) > 0 }
        .sortedByDescending { courseStates[it.id]?.lastOpened ?: 0 }.take(6)
    val recommended: List<Course> get() = Learning.recommend(
        courses, Learning.Profile(profile.level, profile.goal, profile.dailyMinutes), courses.associate { it.id to completed(it.id) },
    )
    fun certificate(c: Course): Learning.CertificateCheck {
        val s = courseStates[c.id]
        return Learning.CertificateCheck(completed(c.id).count { id -> c.chapters.any { it.id == id } }, c.chapters.size, s?.examBest, s?.projectDoneAt != null)
    }
    /** Where "Continue" should open: the last chapter read, else the first not completed. */
    fun resumeChapter(c: Course): String? {
        val last = courseStates[c.id]?.lastChapterId?.takeIf { id -> c.chapters.any { it.id == id } }
        if (last != null && chapterState(c.id, last)?.completedAt == null) return last
        val done = completed(c.id)
        return (c.chapters.firstOrNull { it.id !in done } ?: c.chapters.firstOrNull())?.id
    }
}

class LearnViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.container.learn
    private val courses = MutableStateFlow<Result<List<Course>>?>(null)

    val state: StateFlow<LearnUi> = combine(courses, repo.chapterStates, repo.courseStates, repo.days, repo.profile) { c, ch, cs, d, p ->
        LearnUi(
            loading = c == null,
            error = c?.exceptionOrNull()?.let { "Courses could not be loaded: ${it.message}" },
            courses = c?.getOrNull().orEmpty(),
            chapters = ch.groupBy { it.courseId }.mapValues { e -> e.value.associateBy { it.chapterId } },
            courseStates = cs.associateBy { it.courseId },
            days = d.associate { it.day to it.minutes },
            profile = p ?: LearnProfileEntity(),
            hasProfile = p != null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LearnUi())

    init { load() }

    fun load() = viewModelScope.launch {
        courses.value = null
        courses.value = runCatching { repo.courses() }
    }

    fun opened(c: String, ch: String?) = viewModelScope.launch { repo.opened(c, ch) }
    fun savePosition(c: String, ch: String, pos: Int) = viewModelScope.launch { repo.savePosition(c, ch, pos) }
    fun setCompleted(c: String, ch: String, done: Boolean) = viewModelScope.launch { repo.setCompleted(c, ch, done) }
    fun setBookmarked(c: String, ch: String, on: Boolean) = viewModelScope.launch { repo.setBookmarked(c, ch, on) }
    fun setNote(c: String, ch: String, note: String) = viewModelScope.launch { repo.setNote(c, ch, note) }
    fun toggleHighlight(c: String, ch: String, block: Int) = viewModelScope.launch { repo.toggleHighlight(c, ch, block) }
    fun quizResult(c: String, ch: String, percent: Int) = viewModelScope.launch { repo.quizResult(c, ch, percent) }
    fun examResult(c: String, percent: Int) = viewModelScope.launch { repo.examResult(c, percent) }
    fun saveProject(c: String, text: String, submit: Boolean) = viewModelScope.launch { repo.saveProject(c, text, submit) }
    fun issueCertificate(c: String) = viewModelScope.launch { repo.issueCertificate(c) }
    fun addReadingMinute(title: String) = viewModelScope.launch { repo.addReadingMinutes(1, title) }
    fun saveProfile(p: LearnProfileEntity) = viewModelScope.launch { repo.saveProfile(p) }
}
