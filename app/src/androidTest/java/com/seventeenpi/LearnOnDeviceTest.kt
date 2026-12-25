package com.seventeenpi

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seventeenpi.data.db.GrowthDatabase
import com.seventeenpi.data.db.LearnDatabase
import com.seventeenpi.data.repositories.GrowthRepository
import com.seventeenpi.data.repositories.LearnRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Learn New Skills on a real Android runtime: all 20 courses load from assets; progress is saved. */
@RunWith(AndroidJUnit4::class)
class LearnOnDeviceTest {
    private lateinit var learnDb: LearnDatabase
    private lateinit var growthDb: GrowthDatabase
    private lateinit var repo: LearnRepository

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        learnDb = Room.inMemoryDatabaseBuilder(ctx, LearnDatabase::class.java).build()
        growthDb = Room.inMemoryDatabaseBuilder(ctx, GrowthDatabase::class.java).build()
        repo = LearnRepository(ctx, learnDb, GrowthRepository(growthDb))
    }

    @After fun tearDown() { learnDb.close(); growthDb.close() }

    @Test fun allCoursesLoadWithChaptersAndQuizzes() = runBlocking {
        val courses = repo.courses()
        assertEquals(20, courses.size)
        courses.forEach { c ->
            assertTrue("${c.id} chapters", c.chapters.size >= 2)
            c.chapters.forEach { assertTrue("${c.id}/${it.id} quiz", it.quiz.size >= 5) }
        }
    }

    @Test fun progressBookmarksNotesAndPositionAreSaved() = runBlocking {
        val c = repo.courses().first()
        val ch = c.chapters.first()
        repo.opened(c.id, ch.id)
        repo.savePosition(c.id, ch.id, 7)
        repo.setBookmarked(c.id, ch.id, true)
        repo.setNote(c.id, ch.id, "Remember RAM vs storage")
        repo.toggleHighlight(c.id, ch.id, 3)
        repo.quizResult(c.id, ch.id, 83)
        repo.quizResult(c.id, ch.id, 50) // best score is kept
        repo.setCompleted(c.id, ch.id, true)
        repo.addReadingMinutes(2, c.title)
        val s = repo.chapterStates.first().single()
        assertEquals(7, s.position)
        assertTrue(s.bookmarked)
        assertEquals("Remember RAM vs storage", s.note)
        assertEquals("3", s.highlights)
        assertEquals(83, s.bestQuiz)
        assertTrue(s.completedAt != null)
        assertEquals(ch.id, repo.courseStates.first().single().lastChapterId)
        assertEquals(2, repo.days.first().single().minutes)
    }
}
