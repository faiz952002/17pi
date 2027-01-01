package com.seventeenpi.engine

import com.seventeenpi.engine.Levels.Badge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelsTest {
    @Test fun nothingOnTheFirstDay() {
        val s = Levels.summary(100, 100, emptySet(), 0)
        assertEquals(1, s.level); assertEquals(0, s.xp); assertEquals(0, s.cleanDays); assertTrue(s.earned.isEmpty())
    }

    @Test fun sevenCleanDaysGiveTheBadge() {
        val s = Levels.summary(100, 107, emptySet(), 0)
        assertEquals(7, s.streak); assertEquals(7, s.bestStreak)
        assertTrue(Badge.CLEAN_7 in s.earned); assertTrue(Badge.CLEAN_30 !in s.earned)
        assertEquals(70, s.xp)
    }

    @Test fun aSlipResetsTheStreakButKeepsTheBest() {
        val s = Levels.summary(100, 112, setOf(105L), 0)   // days 100..111; 105 slipped
        assertEquals(11, s.cleanDays); assertEquals(6, s.streak); assertEquals(6, s.bestStreak)
        assertEquals(0, Levels.summary(100, 112, setOf(112L), 0).streak)   // slipped today
    }

    @Test fun focusHoursAndLevels() {
        val s = Levels.summary(100, 100, emptySet(), 10 * 60 + 59)
        assertEquals(10, s.focusHours); assertTrue(Badge.FOCUS_10 in s.earned)
        assertEquals(100, s.xp); assertEquals(2, s.level)
        assertEquals(listOf(0, 100, 300, 600), (1..4).map { Levels.xpFor(it) })
        assertEquals(3, Levels.levelOf(300)); assertEquals(2, Levels.levelOf(299))
        assertEquals(0, s.percentToNext)
    }
}
