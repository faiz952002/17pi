package com.seventeenpi.engine

import com.seventeenpi.engine.learn.Block
import com.seventeenpi.engine.learn.CourseParser
import com.seventeenpi.engine.learn.Learning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LearnEngineTest {
    private val course = """
        title: Test Course
        category: Career & Business
        level: Beginner
        hours: 5
        color: #34A853
        summary: A short test course.
        ---
        ## Introduction
        Hello **world**.
        ## What you will learn
        - One
        - Two
        ## Final project
        Build something.
    """.trimIndent()

    private val ch1 = """
        part: 1
        title: First steps
        minutes: 12
        ---
        # Big heading
        Some text
        on two lines.

        - a
        - b

        1. first
        2. second

        > Tip: Practise daily.

        | Item | Cost |
        |---|---|
        | Rent | 5000 |

        ## Quiz
        Q: What is 2 + 2?
        - 3
        * 4
        - 5
        > Two plus two is four.
        Q: Pick B
        - A
        * B
    """.trimIndent()

    private val ch2 = "part: 2\ntitle: Second\n---\nText about budgets.\n## Quiz\nQ: Yes?\n* Yes\n- No\n"

    @Test fun parsesCourseChaptersAndBlocks() {
        val c = CourseParser.parseCourse("test", course, listOf("02-second.md" to ch2, "01-first.md" to ch1))
        assertEquals("Test Course", c.title)
        assertEquals(0xFF34A853, c.color)
        assertEquals(listOf("One", "Two"), c.bullets("What you will learn"))
        assertEquals(listOf("01-first", "02-second"), c.chapters.map { it.id })
        val b = c.chapters[0].blocks
        assertEquals(Block.Heading(1, "Big heading"), b[0])
        assertEquals(Block.Paragraph("Some text on two lines."), b[1])
        assertEquals(Block.Bullets(listOf("a", "b")), b[2])
        assertEquals(Block.Numbered(listOf("first", "second")), b[3])
        assertEquals(Block.Callout("tip", "Practise daily."), b[4])
        assertEquals(Block.Table(listOf("Item", "Cost"), listOf(listOf("Rent", "5000"))), b[5])
        assertEquals(2, c.chapters[0].quiz.size)
        assertEquals(1, c.chapters[0].quiz[0].correct)
        assertEquals("Two plus two is four.", c.chapters[0].quiz[0].explanation)
        assertEquals("02-second", c.next("01-first")?.id)
        assertEquals("01-first", c.previous("02-second")?.id)
        assertEquals(null, c.previous("01-first"))
        assertEquals(3, c.finalExam().size)
    }

    @Test fun badQuizIsRejected() {
        val noCorrect = runCatching { CourseParser.parseQuiz(listOf("Q: x", "- a", "- b")) }
        assertTrue(noCorrect.exceptionOrNull() is CourseParser.FormatException)
        val twoCorrect = runCatching { CourseParser.parseQuiz(listOf("Q: x", "* a", "* b")) }
        assertTrue(twoCorrect.exceptionOrNull() is CourseParser.FormatException)
    }

    @Test fun scoringAndPassMark() {
        val qs = CourseParser.parseQuiz(listOf("Q: a", "* 1", "- 2", "Q: b", "- 1", "* 2", "Q: c", "* 1", "- 2"))
        val s = Learning.score(qs, listOf(0, 1, null))
        assertEquals(2, s.correct); assertEquals(67, s.percent); assertFalse(s.passed)
        assertTrue(Learning.score(qs, listOf(0, 1, 0)).passed)
        assertFalse(Learning.score(emptyList(), emptyList()).passed)
    }

    @Test fun certificateNeedsChaptersExamAndProject() {
        assertFalse(Learning.CertificateCheck(0, 4, null, false).eligible) // just opening is not enough
        assertFalse(Learning.CertificateCheck(4, 4, 65, true).eligible)
        assertFalse(Learning.CertificateCheck(4, 4, 90, false).eligible)
        assertFalse(Learning.CertificateCheck(3, 4, 90, true).eligible)
        assertTrue(Learning.CertificateCheck(4, 4, 70, true).eligible)
        assertEquals(3, Learning.CertificateCheck(0, 4, null, false).missing.size)
    }

    @Test fun streakCountsBackFromTodayOrYesterday() {
        assertEquals(3, Learning.streak(setOf(10, 9, 8, 5), 10))
        assertEquals(3, Learning.streak(setOf(9, 8, 7), 10))
        assertEquals(0, Learning.streak(setOf(7), 10))
    }

    @Test fun searchAndRecommend() {
        val c = CourseParser.parseCourse("test", course, listOf("01-first.md" to ch1, "02-second.md" to ch2))
        assertEquals(1, Learning.searchCourses(listOf(c), "career").size)
        assertEquals("02-second", Learning.searchInCourse(c, "budget").single().chapter?.id)
        val rec = Learning.recommend(listOf(c), Learning.Profile(goal = "Start a business or freelance"), mapOf("test" to setOf("01-first", "02-second")))
        assertTrue(rec.isEmpty()) // finished courses are not recommended
    }
}
