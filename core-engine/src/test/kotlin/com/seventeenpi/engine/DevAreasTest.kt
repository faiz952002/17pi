package com.seventeenpi.engine

import com.seventeenpi.engine.growth.DevAreas
import com.seventeenpi.engine.growth.LifeContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DevAreasTest {
    @Test fun everyLessonIsComplete() {
        DevAreas.lessons.forEach { l ->
            assertTrue(l.key, l.short.isNotBlank() && l.detail.length > l.short.length)
            assertTrue(l.key, l.examples.size >= 2 && l.steps.size >= 3 && l.quiz.size >= 2)
            l.quiz.forEach { q -> assertTrue(l.key, q.right in q.options.indices && q.options.size >= 3) }
        }
        val keys = DevAreas.lessons.map { it.key } + LifeContent.lessons.map { it.key }
        assertEquals("lesson keys are unique", keys.size, keys.toSet().size)
    }

    @Test fun everyIslamicValueHasASource() {
        DevAreas.spiritual.values.forEach { assertTrue(it.name, Regex("Qur'an \\d+:\\d+|Sahih al-Bukhari \\d+|Sahih Muslim \\d+").containsMatchIn(it.reference)) }
        DevAreas.spiritual.lessons.forEach { assertTrue(it.key, it.reference.isNotBlank()) }
    }

    @Test fun tipsChangeDaily() {
        val a = DevAreas.self
        assertTrue(DevAreas.tipOf(a, 10) != DevAreas.tipOf(a, 11))
        assertEquals(DevAreas.tipOf(a, 10), DevAreas.tipOf(a, 10))
        assertTrue(DevAreas.challengeOf(a, -3) in a.challenges)
    }

    @Test fun recommendationsFollowInterestsAndSkipFinished() {
        val pool = listOf("a" to "Self", "b" to "Self", "c" to "Money", "d" to "Creativity")
        val r = DevAreas.recommend(pool, setOf("Self Improvement"), setOf("a"), day = 0)
        assertEquals(listOf("b"), r)
        assertEquals(setOf("c", "d", "b"), DevAreas.recommend(pool, emptySet(), setOf("a"), 5).toSet())
        assertEquals(listOf("c"), DevAreas.recommend(pool, setOf("Self Improvement"), setOf("a", "b", "d"), 0))
        assertTrue(DevAreas.recommend(pool, emptySet(), setOf("a", "b", "c", "d"), 0).isEmpty())
    }
}
