package com.seventeenpi.engine

/**
 * Time blocking: during a schedule's window, chosen short-video surfaces and whole apps are blocked.
 * [startMin]/[endMin] are minutes after midnight; an end before the start runs over midnight (22:00–06:00),
 * and that night belongs to the day it started. [days] uses 1 = Monday … 7 = Sunday (ISO). Equal start and end = all day.
 */
data class BlockSchedule(
    val id: Long,
    val name: String,
    val startMin: Int,
    val endMin: Int,
    val days: Set<Int> = (1..7).toSet(),
    val shortForms: Set<ShortForm> = emptySet(),
    /** Whole apps (package names) blocked during the window. */
    val apps: Set<String> = emptySet(),
    val enabled: Boolean = true,
) {
    init {
        require(startMin in 0 until DAY && endMin in 0 until DAY) { "time out of range" }
        require(days.all { it in 1..7 }) { "day out of range" }
    }

    /** [day] 1..7 (ISO), [minute] 0..1439, local time. */
    fun isActive(day: Int, minute: Int): Boolean {
        if (!enabled || days.isEmpty()) return false
        return when {
            startMin == endMin -> day in days
            startMin < endMin -> day in days && minute >= startMin && minute < endMin
            else -> (day in days && minute >= startMin) || (prev(day) in days && minute < endMin)
        }
    }

    val blocksSomething: Boolean get() = shortForms.isNotEmpty() || apps.isNotEmpty()

    companion object {
        const val DAY = 24 * 60
        private fun prev(day: Int) = if (day == 1) 7 else day - 1

        fun hhmm(min: Int): String = "%02d:%02d".format(min / 60, min % 60)

        // Storage: one schedule per line, fields separated by tabs (names have tabs and new lines removed).
        fun encode(list: List<BlockSchedule>): String = list.joinToString("\n") { s ->
            listOf(
                s.id.toString(), s.name.replace(Regex("[\\t\\n\\r]"), " "), s.startMin.toString(), s.endMin.toString(),
                s.days.sorted().joinToString(","), s.shortForms.joinToString(",") { it.name },
                s.apps.sorted().joinToString(","), if (s.enabled) "1" else "0",
            ).joinToString("\t")
        }

        /** Lines that cannot be read are skipped, never guessed. */
        fun decode(text: String?): List<BlockSchedule> = text.orEmpty().lines().filter { it.isNotBlank() }.mapNotNull { line ->
            runCatching {
                val f = line.split("\t")
                fun set(i: Int) = f.getOrElse(i) { "" }.split(",").filter { it.isNotBlank() }
                BlockSchedule(
                    id = f[0].toLong(), name = f[1], startMin = f[2].toInt(), endMin = f[3].toInt(),
                    days = set(4).map { it.toInt() }.toSet(),
                    shortForms = set(5).mapNotNull { n -> ShortForm.entries.firstOrNull { it.name == n } }.toSet(),
                    apps = set(6).toSet(),
                    enabled = f.getOrElse(7) { "1" } != "0",
                )
            }.getOrNull()
        }
    }
}

/** What is blocked right now: always-on choices plus every active schedule. */
data class ActiveBlocks(val shortForms: Set<ShortForm>, val apps: Set<String>, val untilMin: Int? = null) {
    companion object {
        fun at(day: Int, minute: Int, always: Set<ShortForm>, schedules: List<BlockSchedule>): ActiveBlocks {
            val on = schedules.filter { it.isActive(day, minute) }
            return ActiveBlocks(
                shortForms = always + on.flatMap { it.shortForms },
                apps = on.flatMap { it.apps }.toSet(),
                untilMin = on.filter { it.apps.isNotEmpty() && it.startMin != it.endMin }.map { it.endMin }.maxOrNull(),
            )
        }
    }
}
