package com.seventeenpi.engine

/**
 * 7. Levels and badges from real records only: clean days (a whole day with no protection turned off, counted
 * from the day tracking began on this phone) and focus minutes the app logged. Nothing is given for free.
 */
object Levels {
    const val XP_PER_CLEAN_DAY = 10
    const val XP_PER_FOCUS_HOUR = 10

    enum class Badge(val title: String, val need: String, val kind: Kind, val target: Int) {
        CLEAN_1("First clean day", "1 clean day", Kind.CLEAN_STREAK, 1),
        CLEAN_3("3 days clean", "3 clean days in a row", Kind.CLEAN_STREAK, 3),
        CLEAN_7("7 din saaf", "7 clean days in a row", Kind.CLEAN_STREAK, 7),
        CLEAN_30("30 days clean", "30 clean days in a row", Kind.CLEAN_STREAK, 30),
        CLEAN_90("90 days clean", "90 clean days in a row", Kind.CLEAN_STREAK, 90),
        FOCUS_1("First focus hour", "1 hour of focus", Kind.FOCUS_HOURS, 1),
        FOCUS_10("10 focus hours", "10 hours of focus", Kind.FOCUS_HOURS, 10),
        FOCUS_50("50 focus hours", "50 hours of focus", Kind.FOCUS_HOURS, 50),
        FOCUS_100("100 focus hours", "100 hours of focus", Kind.FOCUS_HOURS, 100);
        enum class Kind { CLEAN_STREAK, FOCUS_HOURS }
    }

    data class Summary(
        val level: Int, val xp: Int, val levelStartXp: Int, val nextLevelXp: Int,
        val cleanDays: Int, val streak: Int, val bestStreak: Int, val focusHours: Int,
        val earned: List<Badge>, val next: List<Pair<Badge, Int>>,   // badge → progress 0..100
    ) {
        val percentToNext: Int get() = ((xp - levelStartXp) * 100 / (nextLevelXp - levelStartXp).coerceAtLeast(1)).coerceIn(0, 100)
    }

    /** XP needed to reach [level]: 0, 100, 300, 600, 1000… (each level needs 100 more than the last). */
    fun xpFor(level: Int): Int = 50 * (level - 1) * level

    fun levelOf(xp: Int): Int { var l = 1; while (xpFor(l + 1) <= xp) l++; return l }

    /**
     * [startDay]: first tracked day (epoch day). Only finished days count, so today is never clean yet.
     * [slipDays]: days a protection was turned off. [focusMinutes]: all logged focus minutes.
     */
    fun summary(startDay: Long, today: Long, slipDays: Set<Long>, focusMinutes: Long): Summary {
        var clean = 0; var run = 0; var best = 0
        var d = startDay
        while (d < today) {
            if (d in slipDays) run = 0 else { clean++; run++; if (run > best) best = run }
            d++
        }
        // a slip today breaks the current streak at once
        val streak = if (today in slipDays) 0 else run
        val hours = (focusMinutes.coerceAtLeast(0) / 60).toInt()
        val xp = clean * XP_PER_CLEAN_DAY + hours * XP_PER_FOCUS_HOUR
        val level = levelOf(xp)
        fun value(b: Badge) = if (b.kind == Badge.Kind.CLEAN_STREAK) best else hours
        val earned = Badge.entries.filter { value(it) >= it.target }
        val next = Badge.Kind.entries.mapNotNull { k ->
            Badge.entries.firstOrNull { it.kind == k && value(it) < it.target }?.let { it to (value(it) * 100 / it.target) }
        }
        return Summary(level, xp, xpFor(level), xpFor(level + 1), clean, streak, best, hours, earned, next)
    }
}
