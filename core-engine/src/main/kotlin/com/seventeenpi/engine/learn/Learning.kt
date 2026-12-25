package com.seventeenpi.engine.learn

/** Quiz scoring, pass rules, certificates, streaks, search and recommendations (no Android code). */
object Learning {
    const val PASS_PERCENT = 70

    data class Score(val correct: Int, val total: Int) {
        val percent: Int get() = if (total == 0) 0 else Math.round(correct * 100f / total)
        val passed: Boolean get() = total > 0 && percent >= PASS_PERCENT
    }

    /** answers[i] = chosen option index for question i, or null if not answered (counts as wrong). */
    fun score(questions: List<Question>, answers: List<Int?>): Score =
        Score(questions.indices.count { answers.getOrNull(it) == questions[it].correct }, questions.size)

    /** Why a certificate is (not) available. A certificate is never given just for opening a course. */
    data class CertificateCheck(val chaptersDone: Int, val chaptersTotal: Int, val examBest: Int?, val projectDone: Boolean) {
        val allChapters get() = chaptersTotal > 0 && chaptersDone >= chaptersTotal
        val examPassed get() = (examBest ?: 0) >= PASS_PERCENT
        val eligible get() = allChapters && examPassed && projectDone
        val missing: List<String> get() = buildList {
            if (!allChapters) add("Complete all chapters (${chaptersDone}/${chaptersTotal})")
            if (!examPassed) add("Pass the final exam with $PASS_PERCENT% or more" + (examBest?.let { " (best so far: $it%)" } ?: ""))
            if (!projectDone) add("Finish and submit the practical project")
        }
    }

    fun courseProgress(course: Course, completed: Set<String>): Int =
        if (course.chapters.isEmpty()) 0 else Math.round(course.chapters.count { it.id in completed } * 100f / course.chapters.size)

    /** Consecutive days with learning, ending today (or yesterday, so the streak is not lost before today's lesson). */
    fun streak(learningDays: Set<Long>, today: Long): Int {
        var day = if (today in learningDays) today else today - 1
        var n = 0
        while (day in learningDays) { n++; day-- }
        return n
    }

    data class Hit(val course: Course, val chapter: Chapter?, val snippet: String)

    /** Library search: titles, categories and summaries. */
    fun searchCourses(courses: List<Course>, query: String): List<Course> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return courses
        return courses.filter { c -> listOf(c.title, c.category, c.summary, c.level).any { it.lowercase().contains(q) } }
    }

    /** Search inside one course: chapter titles and text, with a short snippet around the match. */
    fun searchInCourse(course: Course, query: String, max: Int = 30): List<Hit> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        return course.chapters.mapNotNull { ch ->
            val text = ch.plainText
            val at = text.lowercase().indexOf(q)
            when {
                ch.title.lowercase().contains(q) -> Hit(course, ch, ch.title)
                at >= 0 -> Hit(course, ch, "…" + text.substring((at - 50).coerceAtLeast(0), (at + q.length + 70).coerceAtMost(text.length)).replace('\n', ' ') + "…")
                else -> null
            }
        }.take(max)
    }

    data class Profile(val level: String = "Beginner", val goal: String = "", val dailyMinutes: Int = 15)

    /** Goal → course categories. The user's own goal decides the order; nothing is guessed about them. */
    val GOALS = linkedMapOf(
        "Get a job or a better job" to listOf("Career & Business", "Technology & Digital Skills", "Communication & Knowledge"),
        "Start a business or freelance" to listOf("Career & Business", "Creative & Practical Skills"),
        "Learn technology" to listOf("Technology & Digital Skills"),
        "Speak and communicate better" to listOf("Communication & Knowledge"),
        "Be creative" to listOf("Creative & Practical Skills"),
    )

    /** Recommended: courses not finished, in the user's goal categories first, matching their level first. */
    fun recommend(courses: List<Course>, profile: Profile, completedByCourse: Map<String, Set<String>>, max: Int = 6): List<Course> {
        val cats = GOALS[profile.goal].orEmpty()
        return courses
            .filter { courseProgress(it, completedByCourse[it.id].orEmpty()) < 100 }
            .sortedWith(
                compareBy<Course>(
                    { c -> cats.indexOf(c.category).let { if (it < 0) 99 else it } },
                    { c -> if (c.level.equals(profile.level, true)) 0 else 1 },
                    { c -> -courseProgress(c, completedByCourse[c.id].orEmpty()) },
                ),
            )
            .take(max)
    }
}
