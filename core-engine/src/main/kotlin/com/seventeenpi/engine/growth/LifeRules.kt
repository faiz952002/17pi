package com.seventeenpi.engine.growth

import kotlin.math.roundToInt

/*
 * Rules for the Personal Development system (Dec 2026): habits, tasks, money, challenges and the growth score.
 * Days are epoch days. Weekdays use ISO numbers 1 = Monday … 7 = Sunday. Every number comes from what the person
 * recorded; nothing is estimated or invented.
 */

object Days {
    /** ISO weekday (1 = Monday) of an epoch day. 1970-01-01 was a Thursday (4). */
    fun weekday(day: Long): Int = (Math.floorMod(day + 3, 7L) + 1).toInt()

    /** Bit mask of weekdays: bit (weekday-1). */
    const val EVERY_DAY = 0b1111111
    const val WEEKDAYS = 0b0011111
    fun isOn(mask: Int, day: Long): Boolean = mask and (1 shl (weekday(day) - 1)) != 0
}

/**
 * A habit check-in record. For a GOOD habit a check means "done"; for a habit to REDUCE (a bad habit) a check means
 * "stayed away from it today". Either way, a check is the good outcome, so streaks and percentages read the same.
 */
object HabitStats {
    /**
     * Current streak: scheduled days in a row that were checked, counting back from today. Today not yet checked does
     * not break the streak (the day is not over). Days before [createdDay] are not counted.
     */
    fun streak(today: Long, createdDay: Long, mask: Int, checks: Set<Long>): Int {
        var n = 0
        var d = today
        if (Days.isOn(mask, d) && d !in checks) d--
        while (d >= createdDay) {
            if (Days.isOn(mask, d)) { if (d in checks) n++ else break }
            d--
        }
        return n
    }

    /** Longest run of checked scheduled days between [createdDay] and [today]. */
    fun best(today: Long, createdDay: Long, mask: Int, checks: Set<Long>): Int {
        var best = 0; var run = 0
        for (d in createdDay..today) {
            if (!Days.isOn(mask, d)) continue
            if (d in checks) { run++; if (run > best) best = run } else if (d != today) run = 0
        }
        return best
    }

    /** Scheduled days in [from]..[to] (not before [createdDay]), how many checked, and the missed days (today excluded). */
    data class Range(val scheduled: Int, val done: Int, val missed: List<Long>) {
        val percent: Int? get() = if (scheduled == 0) null else (100.0 * done / scheduled).roundToInt()
    }

    fun range(from: Long, to: Long, today: Long, createdDay: Long, mask: Int, checks: Set<Long>): Range {
        var s = 0; var done = 0; val missed = ArrayList<Long>()
        for (d in maxOf(from, createdDay)..minOf(to, today)) {
            if (!Days.isOn(mask, d)) continue
            s++
            if (d in checks) done++ else if (d < today) missed += d
        }
        return Range(s, done, missed)
    }
}

enum class Recurrence { NONE, DAILY, WEEKDAYS, WEEKLY, MONTHLY }

object TaskRules {
    /**
     * Whether a task shows on [day]. A one-off task shows on its due day (or every day until done when it has no due
     * day, and stays visible while overdue). A recurring task shows on each matching day from its start day.
     */
    fun isDue(day: Long, startDay: Long, recurrence: Recurrence, dueDay: Long?, doneOneOff: Boolean): Boolean = when (recurrence) {
        Recurrence.NONE -> !doneOneOff && (dueDay == null || dueDay <= day)
        Recurrence.DAILY -> day >= startDay
        Recurrence.WEEKDAYS -> day >= startDay && Days.weekday(day) <= 5
        Recurrence.WEEKLY -> day >= startDay && Days.weekday(day) == Days.weekday(startDay)
        Recurrence.MONTHLY -> day >= startDay && java.time.LocalDate.ofEpochDay(day).dayOfMonth ==
            minOf(java.time.LocalDate.ofEpochDay(startDay).dayOfMonth, java.time.LocalDate.ofEpochDay(day).lengthOfMonth())
    }

    fun isOverdue(day: Long, recurrence: Recurrence, dueDay: Long?, doneOneOff: Boolean): Boolean =
        recurrence == Recurrence.NONE && !doneOneOff && dueDay != null && dueDay < day
}

/** Money is kept in paise (whole numbers) so totals never drift. */
object Money {
    fun parse(text: String): Long? {
        val t = text.trim().replace(",", "").removePrefix("₹").trim()
        if (!Regex("^\\d{1,9}(\\.\\d{1,2})?$").matches(t)) return null
        val parts = t.split(".")
        val rupees = parts[0].toLong()
        val paise = parts.getOrNull(1)?.padEnd(2, '0')?.toLong() ?: 0
        return rupees * 100 + paise
    }

    fun format(paise: Long): String {
        val neg = paise < 0; val p = kotlin.math.abs(paise)
        val r = p / 100; val f = p % 100
        val s = indian(r) + if (f == 0L) "" else ".%02d".format(f)
        return (if (neg) "-₹" else "₹") + s
    }

    /** 1234567 → "12,34,567". */
    private fun indian(n: Long): String {
        val s = n.toString()
        if (s.length <= 3) return s
        val last = s.takeLast(3); var rest = s.dropLast(3)
        val parts = ArrayList<String>()
        while (rest.length > 2) { parts.add(0, rest.takeLast(2)); rest = rest.dropLast(2) }
        if (rest.isNotEmpty()) parts.add(0, rest)
        return parts.joinToString(",") + "," + last
    }

    data class Budget(val limit: Long, val spent: Long) {
        val left: Long get() = limit - spent
        val percent: Int get() = if (limit <= 0) 0 else (100.0 * spent / limit).roundToInt()
        val over: Boolean get() = spent > limit
    }

    fun byCategory(expenses: List<Pair<String, Long>>): Map<String, Long> =
        expenses.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }.toList().sortedByDescending { it.second }.toMap()
}

/** Built-in challenges: each is a daily action done for N days in a row. */
data class Challenge(val key: String, val title: String, val area: String, val days: Int, val daily: String)

object Challenges {
    val all: List<Challenge> = listOf(
        Challenge("read7", "7-day reading", "Learning", 7, "Read at least 10 pages"),
        Challenge("walk7", "7-day walk", "Fitness", 7, "Walk 20 minutes"),
        Challenge("water7", "7-day water", "Health", 7, "Drink 8 glasses of water"),
        Challenge("focus21", "21-day deep focus", "Focus", 21, "One 25-minute focus session"),
        Challenge("learn21", "21-day learning", "Learning", 21, "Learn something for 15 minutes"),
        Challenge("clean30", "30-day clean mind", "Habits", 30, "Stay away from porn today"),
        Challenge("wake21", "21-day early rise", "Habits", 21, "Wake up at your chosen time"),
        Challenge("kind30", "30-day kindness", "Character", 30, "Do one kind thing for someone"),
        Challenge("grat21", "21-day gratitude", "Mind", 21, "Write 3 things you are grateful for"),
        Challenge("fit30", "30-day home workout", "Fitness", 30, "A 15-minute home workout"),
    )
    fun byKey(key: String) = all.firstOrNull { it.key == key }

    /**
     * Progress of a joined challenge. The current run counts checked days in a row ending today or yesterday; a missed
     * day does not erase history, it only starts a new run (no shame, no penalty).
     */
    data class Progress(val run: Int, val totalChecked: Int, val completed: Boolean)

    fun progress(c: Challenge, startDay: Long, today: Long, checks: Set<Long>): Progress {
        val streak = HabitStats.streak(today, startDay, Days.EVERY_DAY, checks)
        val done = HabitStats.best(today, startDay, Days.EVERY_DAY, checks) >= c.days
        return Progress(minOf(streak, c.days), checks.count { it in startDay..today }, done)
    }
}

/**
 * Personal growth score for a week, 0..100, from five recorded parts, each scored against the person's own
 * targets: habits done, goals done, focus minutes, learning minutes, mindfulness/fitness minutes. Parts with nothing
 * set up are left out (not counted as zero), so the score never punishes what the person did not choose.
 */
object GrowthScore {
    data class Inputs(
        val habitPercent: Int?, val goalPercent: Int?,
        val focusMinutes: Long, val focusTarget: Long,
        val learningMinutes: Long, val learningTarget: Long,
        val wellbeingMinutes: Long, val wellbeingTarget: Long,
    )

    fun score(i: Inputs): Int? {
        val parts = buildList {
            i.habitPercent?.let { add(it.coerceIn(0, 100)) }
            i.goalPercent?.let { add(it.coerceIn(0, 100)) }
            if (i.focusTarget > 0) add(part(i.focusMinutes, i.focusTarget))
            if (i.learningTarget > 0) add(part(i.learningMinutes, i.learningTarget))
            if (i.wellbeingTarget > 0) add(part(i.wellbeingMinutes, i.wellbeingTarget))
        }
        return if (parts.isEmpty()) null else parts.average().roundToInt()
    }

    private fun part(v: Long, target: Long) = (100.0 * v / target).coerceIn(0.0, 100.0).roundToInt()
}

object Months {
    fun start(day: Long): Long = java.time.LocalDate.ofEpochDay(day).withDayOfMonth(1).toEpochDay()
    fun end(day: Long): Long = java.time.LocalDate.ofEpochDay(day).let { it.withDayOfMonth(it.lengthOfMonth()) }.toEpochDay()
    /** "2026-12" */
    fun key(day: Long): String = java.time.LocalDate.ofEpochDay(day).let { "%04d-%02d".format(it.year, it.monthValue) }
}
