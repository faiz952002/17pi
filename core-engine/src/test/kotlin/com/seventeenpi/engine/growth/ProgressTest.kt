package com.seventeenpi.engine.growth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressTest {
    // 2026-12-21 is a Monday: epoch day 20808.
    private val monday = 20808L

    @Test fun weekStartsOnMonday() {
        assertEquals(monday, Week.start(monday))
        assertEquals(monday, Week.start(monday + 6)) // Sunday
        assertEquals(monday + 7, Week.start(monday + 7))
        assertEquals(1, Week.elapsed(monday))
        assertEquals(7, Week.elapsed(monday + 6))
        assertEquals(-3L, Week.start(0)) // 1970-01-01 Thursday → Monday 1969-12-29
    }

    @Test fun goalCompletionCountsOnlyDaysGoalsExisted() {
        val today = monday + 2 // Wednesday
        // Goal 1 from Monday, goal 2 created Wednesday.
        val active = { d: Long -> if (d < monday + 2) setOf(1L) else setOf(1L, 2L) }
        val checks = setOf(1L to monday, 1L to monday + 1, 1L to monday + 2, 2L to monday + 2)
        val w = GoalProgress.week(today, active, checks)
        assertEquals(100, w.completionPercent)
        assertEquals(3, w.daysAllDone)
    }

    @Test fun partialWeek() {
        val today = monday + 3
        val active = { _: Long -> setOf(1L, 2L) }
        val checks = setOf(1L to monday, 2L to monday, 1L to monday + 1)
        val w = GoalProgress.week(today, active, checks)
        assertEquals(38, w.completionPercent) // 3 of 8
        assertEquals(1, w.daysAllDone)
    }

    @Test fun noGoalsMeansNoPercentNotZero() {
        assertNull(GoalProgress.week(monday, { emptySet() }, emptySet()).completionPercent)
    }

    @Test fun changeNeedsLastWeek() {
        assertNull(Change.percent(10, 0))
        assertEquals(25, Change.percent(10, 8))
        assertEquals(-50, Change.percent(5, 10))
        assertEquals("+25%", Change.label(25))
        assertEquals("-50%", Change.label(-50))
        assertNull(Change.label(null))
    }

    @Test fun durations() {
        assertEquals("2h 16m", Durations.minutes(136))
        assertEquals("45m", Durations.minutes(45))
        assertEquals("3h", Durations.minutes(180))
        assertEquals("0m", Durations.minutes(0))
    }
}
