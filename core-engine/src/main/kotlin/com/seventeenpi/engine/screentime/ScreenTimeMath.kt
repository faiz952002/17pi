package com.seventeenpi.engine.screentime

/** An app came to the front (start = true) or left it, at [at] (ms). Read from Android's usage events on the phone. */
data class UsageEvent(val pkg: String, val at: Long, val start: Boolean)

/** One app's time on screen in a period. */
data class AppTime(val pkg: String, val ms: Long)

/**
 * Screen time: how long each app was on screen between [from] and [to], from its start/stop events. Only one app is
 * in front at a time, so a start ends whatever app was in front before it. An app in front when the period began is
 * counted from [from]; one still in front at the end is counted until [to] (or [now], if earlier). Nothing leaves the phone.
 */
object ScreenTimeMath {
    fun perApp(events: List<UsageEvent>, from: Long, to: Long, now: Long = to, ignore: Set<String> = emptySet()): List<AppTime> {
        val end = minOf(to, now)
        if (end <= from) return emptyList()
        val total = HashMap<String, Long>()
        var front: String? = null
        var since = from
        fun close(at: Long) {
            val p = front ?: return
            val a = maxOf(since, from); val b = minOf(at, end)
            if (b > a && p !in ignore) total[p] = (total[p] ?: 0L) + (b - a)
            front = null
        }
        // an app that stops first without a start in the period was in front since the beginning
        events.sortedBy { it.at }.firstOrNull { it.at >= from }?.let { if (!it.start) { front = it.pkg; since = from } }
        for (e in events.sortedBy { it.at }) {
            if (e.at > end) break
            if (e.start) { close(e.at); front = e.pkg; since = e.at }
            else if (e.pkg == front) close(e.at)
        }
        close(end)
        return total.map { AppTime(it.key, it.value) }.filter { it.ms >= 1_000 }.sortedByDescending { it.ms }
    }

    fun total(list: List<AppTime>): Long = list.sumOf { it.ms }

    /** Change from [before] to [now] in whole percent; null when there is nothing to compare with. */
    fun change(now: Long, before: Long): Int? = if (before < 60_000) null else Math.round((now - before) * 100.0 / before).toInt()

    /** "2h 05m", "45m", "under 1m". */
    fun label(ms: Long): String {
        val m = ms / 60_000
        return when { m < 1 -> "under 1m"; m < 60 -> "${m}m"; else -> "${m / 60}h ${(m % 60).toString().padStart(2, '0')}m" }
    }
}
