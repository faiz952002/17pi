package com.seventeenpi.core.common

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

/**
 * Personal Development progress kept on this phone: finished lessons (with the day) and the days each area's
 * daily challenge was done. Saved at once, kept across restarts.
 */
object DevProgress {
    data class Snapshot(val lessons: Map<String, Long> = emptyMap(), val challenges: Map<String, Set<Long>> = emptyMap()) {
        fun lessonDone(key: String) = key in lessons
        fun challengeDone(area: String, day: Long) = day in challenges[area].orEmpty()
        /** Days in a row (ending today, or yesterday if today is not done yet) with the area's challenge done. */
        fun streak(area: String, today: Long): Int {
            val days = challenges[area].orEmpty()
            var d = if (today in days) today else today - 1
            var n = 0
            while (d in days) { n++; d-- }
            return n
        }
        fun challengesBetween(from: Long, to: Long): Int = challenges.values.sumOf { s -> s.count { it in from..to } }
        fun lessonsBetween(from: Long, to: Long): Int = lessons.values.count { it in from..to }
    }

    private val _state = MutableStateFlow(Snapshot())
    val state: StateFlow<Snapshot> = _state
    @Volatile private var loaded = false
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("dev_progress", Context.MODE_PRIVATE)

    fun load(ctx: Context): StateFlow<Snapshot> {
        if (!loaded) synchronized(this) {
            if (!loaded) {
                val p = prefs(ctx)
                val lessons = p.getStringSet("lessons", emptySet()).orEmpty().mapNotNull { e ->
                    e.split('@').takeIf { it.size == 2 }?.let { (k, d) -> d.toLongOrNull()?.let { k to it } }
                }.toMap()
                val ch = p.all.keys.filter { it.startsWith("ch_") }.associate { k ->
                    k.removePrefix("ch_") to p.getStringSet(k, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
                }
                _state.value = Snapshot(lessons, ch); loaded = true
            }
        }
        return state
    }

    @Synchronized fun setLesson(ctx: Context, key: String, done: Boolean) {
        load(ctx)
        val m = _state.value.lessons.toMutableMap()
        if (done) m.putIfAbsent(key, LocalDate.now().toEpochDay()) else m.remove(key)
        prefs(ctx).edit().putStringSet("lessons", m.map { "${it.key}@${it.value}" }.toSet()).apply()
        _state.value = _state.value.copy(lessons = m)
    }

    @Synchronized fun setChallenge(ctx: Context, area: String, done: Boolean) {
        load(ctx)
        val today = LocalDate.now().toEpochDay()
        val s = _state.value.challenges[area].orEmpty().let { if (done) it + today else it - today }.filter { it > today - 400 }.toSet()
        prefs(ctx).edit().putStringSet("ch_$area", s.map { it.toString() }.toSet()).apply()
        _state.value = _state.value.copy(challenges = _state.value.challenges + (area to s))
    }
}
