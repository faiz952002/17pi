package com.seventeenpi.engine.growth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LifeContentTest {
    @Test fun keysAreUnique() {
        listOf(LifeContent.sessions.map { it.key }, LifeContent.workouts.map { it.key }, LifeContent.lessons.map { it.key },
            LifeContent.careers.map { it.key }, Challenges.all.map { it.key }).forEach { assertEquals(it.size, it.toSet().size) }
        assertEquals(LifeContent.words.size, LifeContent.words.map { it.word }.toSet().size)
    }

    @Test fun nothingIsEmpty() {
        LifeContent.sessions.forEach { assertTrue(it.key, it.steps.size >= 3 && it.minutes > 0 && it.secondsPerStep >= 10) }
        LifeContent.workouts.forEach { assertTrue(it.key, it.steps.isNotEmpty() && it.steps.all { s -> s.seconds > 0 && s.name.isNotBlank() }) }
        LifeContent.lessons.forEach { assertTrue(it.key, it.points.size >= 3 && it.practice.isNotBlank()) }
        LifeContent.careers.forEach { assertTrue(it.key, it.steps.size >= 4) }
        assertTrue(LifeContent.words.size >= 30 && LifeContent.facts.size >= 10)
    }

    @Test fun factsHaveValidAnswers() {
        LifeContent.facts.forEach { assertTrue(it.question, it.answer in it.options.indices && it.options.toSet().size == it.options.size) }
    }

    @Test fun lessonAreasCoverTheModules() {
        val areas = LifeContent.lessons.map { it.area }.toSet()
        listOf("Money", "Career", "Relationships", "Character", "Learning").forEach { assertTrue(it, it in areas) }
    }

    @Test fun dailyPicksAreStableAndDistinct() {
        val a = LifeContent.daily(LifeContent.words, 20000, 5)
        assertEquals(a, LifeContent.daily(LifeContent.words, 20000, 5))
        assertEquals(5, a.toSet().size)
        assertTrue(LifeContent.daily(emptyList<Int>(), 1, 3).isEmpty())
    }

    @Test fun wordQuizHasTheRightMeaningOnce() {
        for (day in 19990L..20010L) for (i in 0 until 5) {
            val (w, opts) = LifeContent.wordQuiz(day, i)
            assertEquals(4, opts.size)
            assertEquals(1, opts.count { it == w.meaning })
        }
    }
}
