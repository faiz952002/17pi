package com.seventeenpi.engine.growth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LifeRulesTest {
    private fun d(s: String) = LocalDate.parse(s).toEpochDay()
    private val mon = d("2026-12-21") // a Monday

    @Test fun weekdayNumbers() {
        assertEquals(1, Days.weekday(mon))
        assertEquals(7, Days.weekday(mon + 6))
        assertEquals(4, Days.weekday(0))
        assertTrue(Days.isOn(Days.WEEKDAYS, mon + 4))
        assertFalse(Days.isOn(Days.WEEKDAYS, mon + 5))
    }

    @Test fun streakCountsBackAndTodayUncheckedDoesNotBreak() {
        val checks = setOf(mon, mon + 1, mon + 2)
        assertEquals(3, HabitStats.streak(mon + 3, mon, Days.EVERY_DAY, checks))
        assertEquals(4, HabitStats.streak(mon + 3, mon, Days.EVERY_DAY, checks + (mon + 3)))
        assertEquals(0, HabitStats.streak(mon + 4, mon, Days.EVERY_DAY, checks)) // missed mon+3
    }

    @Test fun streakSkipsUnscheduledDays() {
        // weekdays only: Fri checked, weekend off, Mon checked → 2
        val fri = mon + 4
        assertEquals(2, HabitStats.streak(mon + 7, mon, Days.WEEKDAYS, setOf(fri, mon + 7)))
    }

    @Test fun bestRunAndRange() {
        val checks = setOf(mon, mon + 1, mon + 3, mon + 4, mon + 5)
        assertEquals(3, HabitStats.best(mon + 6, mon, Days.EVERY_DAY, checks))
        val r = HabitStats.range(mon, mon + 6, mon + 6, mon, Days.EVERY_DAY, checks)
        assertEquals(7, r.scheduled); assertEquals(5, r.done); assertEquals(listOf(mon + 2), r.missed) // today not missed
        assertEquals(71, r.percent)
        assertNull(HabitStats.range(mon, mon + 6, mon + 6, mon + 10, Days.EVERY_DAY, checks).percent)
    }

    @Test fun taskDueRules() {
        assertTrue(TaskRules.isDue(mon + 2, mon, Recurrence.NONE, mon + 1, false)) // overdue still shows
        assertTrue(TaskRules.isOverdue(mon + 2, Recurrence.NONE, mon + 1, false))
        assertFalse(TaskRules.isDue(mon, mon, Recurrence.NONE, mon + 1, false))
        assertFalse(TaskRules.isDue(mon, mon, Recurrence.NONE, null, true))
        assertTrue(TaskRules.isDue(mon + 7, mon, Recurrence.WEEKLY, null, false))
        assertFalse(TaskRules.isDue(mon + 3, mon, Recurrence.WEEKLY, null, false))
        assertFalse(TaskRules.isDue(mon + 5, mon, Recurrence.WEEKDAYS, null, false))
        // monthly on the 31st → last day of shorter months
        assertTrue(TaskRules.isDue(d("2027-02-28"), d("2027-01-31"), Recurrence.MONTHLY, null, false))
        assertFalse(TaskRules.isDue(d("2027-02-27"), d("2027-01-31"), Recurrence.MONTHLY, null, false))
    }

    @Test fun moneyParseAndFormat() {
        assertEquals(12_345L, Money.parse("123.45"))
        assertEquals(50_000L, Money.parse("₹ 500"))
        assertEquals(150L, Money.parse("1.5"))
        assertEquals(123_456_700L, Money.parse("12,34,567"))
        assertNull(Money.parse("abc")); assertNull(Money.parse("-5")); assertNull(Money.parse("1.234"))
        assertEquals("₹12,34,567", Money.format(123_456_700))
        assertEquals("₹999.05", Money.format(99_905))
        assertEquals("₹0", Money.format(0))
    }

    @Test fun budgetAndCategories() {
        val b = Money.Budget(10_000, 12_500)
        assertTrue(b.over); assertEquals(-2_500, b.left); assertEquals(125, b.percent)
        val c = Money.byCategory(listOf("Food" to 100L, "Travel" to 500L, "Food" to 300L))
        assertEquals(listOf("Travel", "Food"), c.keys.toList()); assertEquals(400L, c["Food"])
    }

    @Test fun challengeProgressNeverErasesHistory() {
        val c = Challenges.byKey("read7")!!
        val p = Challenges.progress(c, mon, mon + 4, setOf(mon, mon + 1, mon + 3, mon + 4))
        assertEquals(2, p.run); assertEquals(4, p.totalChecked); assertFalse(p.completed)
        val full = Challenges.progress(c, mon, mon + 8, (mon..mon + 6).toSet())
        assertTrue(full.completed)
    }

    @Test fun growthScoreLeavesOutWhatIsNotSetUp() {
        assertNull(GrowthScore.score(GrowthScore.Inputs(null, null, 0, 0, 0, 0, 0, 0)))
        assertEquals(80, GrowthScore.score(GrowthScore.Inputs(80, null, 0, 0, 0, 0, 0, 0)))
        // habits 60, focus 150/100 → 100, learning 30/60 → 50 → (60+100+50)/3 = 70
        assertEquals(70, GrowthScore.score(GrowthScore.Inputs(60, null, 150, 100, 30, 60, 0, 0)))
    }

    @Test fun months() {
        assertEquals(d("2026-12-01"), Months.start(d("2026-12-28")))
        assertEquals(d("2027-02-28"), Months.end(d("2027-02-10")))
        assertEquals("2026-12", Months.key(d("2026-12-28")))
    }
}
