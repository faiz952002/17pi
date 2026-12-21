package com.seventeenpi.engine.growth

import kotlin.math.roundToInt

/*
 * Personal Development numbers for the dashboard. Days are epoch days (LocalDate.toEpochDay()).
 * Weeks start on Monday. Every number is computed from what the user actually logged.
 */
object Week {
    /** Monday of the week containing [epochDay]. 1970-01-01 was a Thursday. */
    fun start(epochDay: Long): Long = epochDay - Math.floorMod(epochDay + 3, 7L)
    fun days(epochDay: Long): LongRange = start(epochDay)..(start(epochDay) + 6)
    /** Days of this week up to and including today (1..7). */
    fun elapsed(today: Long): Int = (today - start(today) + 1).toInt()
}

data class GoalWeek(
    /** Checked goals ÷ (active goals × days elapsed), 0..100, or null when there are no goals. */
    val completionPercent: Int?,
    /** Days this week on which every active goal was done. */
    val daysAllDone: Int,
)

object GoalProgress {
    /**
     * [goalsActiveOn] gives the goals that existed on a day (a goal created on Wednesday does not count
     * against Monday). [checks] are (goalId, day) pairs.
     */
    fun week(today: Long, goalsActiveOn: (Long) -> Set<Long>, checks: Set<Pair<Long, Long>>): GoalWeek {
        var possible = 0
        var done = 0
        var full = 0
        for (day in Week.start(today)..today) {
            val goals = goalsActiveOn(day)
            if (goals.isEmpty()) continue
            val d = goals.count { (it to day) in checks }
            possible += goals.size
            done += d
            if (d == goals.size) full++
        }
        return GoalWeek(if (possible == 0) null else (100.0 * done / possible).roundToInt(), full)
    }
}

object Change {
    /** Week-over-week change in percent, or null when last week had nothing to compare with. */
    fun percent(thisWeek: Long, lastWeek: Long): Int? =
        if (lastWeek <= 0) null else (100.0 * (thisWeek - lastWeek) / lastWeek).roundToInt()

    fun label(p: Int?): String? = p?.let { if (it >= 0) "+$it%" else "$it%" }
}

object Durations {
    /** 136 → "2h 16m", 45 → "45m", 0 → "0m". */
    fun minutes(total: Long): String {
        val h = total / 60
        val m = total % 60
        return when {
            h == 0L -> "${m}m"
            m == 0L -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }
}
