package com.seventeenpi.feature.growth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seventeenpi.container
import com.seventeenpi.data.db.ActivityKind
import com.seventeenpi.data.db.GoalEntity
import com.seventeenpi.data.db.SkillEntity
import com.seventeenpi.data.repositories.WeekGrowth
import com.seventeenpi.engine.ProtectionLevel
import com.seventeenpi.engine.growth.Week
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class GrowthUi(
    val today: Long = LocalDate.now().toEpochDay(),
    val week: WeekGrowth = WeekGrowth(),
    val blockedWeek: Int = 0,
    val blockedLastWeek: Int = 0,
    val blurredWeek: Int = 0,
    val blurredLastWeek: Int = 0,
    val skills: List<SkillEntity> = emptyList(),
    val learning: Map<String, Int> = emptyMap(),
    val goals: List<GoalEntity> = emptyList(),
    val checks: Set<Pair<Long, Long>> = emptySet(),
    val focusByDay: Map<Long, Int> = emptyMap(),
    val breathingByDay: Map<Long, Int> = emptyMap(),
)

/** Personal Development state. Every number comes from what was logged on this phone. */
@OptIn(ExperimentalCoroutinesApi::class)
class GrowthViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    private val day = MutableStateFlow(LocalDate.now().toEpochDay())

    val state: StateFlow<GrowthUi> = day.flatMapLatest { today ->
        val zone = ZoneId.systemDefault()
        fun ms(d: Long) = LocalDate.ofEpochDay(d).atStartOfDay(zone).toInstant().toEpochMilli()
        val from = Week.start(today)
        val counts = combine(
            c.stats.countBetween(ProtectionLevel.BLOCK, ms(from), ms(today + 1)),
            c.stats.countBetween(ProtectionLevel.BLOCK, ms(from - 7), ms(from)),
            c.stats.countBetween(ProtectionLevel.BLUR, ms(from), ms(today + 1)),
            c.stats.countBetween(ProtectionLevel.BLUR, ms(from - 7), ms(from)),
        ) { a, b, d, e -> listOf(a, b, d, e) }
        val lists = combine(c.growth.skills, c.growth.learningThisWeek(today), c.growth.activeGoals, c.growth.checksThisWeek(today)) { s, l, g, ch ->
            GrowthUi(today = today, skills = s, learning = l, goals = g, checks = ch)
        }
        val days = combine(c.growth.minutesPerDay(ActivityKind.FOCUS, today), c.growth.minutesPerDay(ActivityKind.BREATHING, today)) { f, b -> f to b }
        combine(c.growth.week(today), counts, lists, days) { w, n, l, (f, b) ->
            l.copy(week = w, blockedWeek = n[0], blockedLastWeek = n[1], blurredWeek = n[2], blurredLastWeek = n[3], focusByDay = f, breathingByDay = b)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GrowthUi())

    /** Call on resume: picks up a new day after midnight. */
    fun refresh() { day.value = LocalDate.now().toEpochDay() }

    fun log(kind: ActivityKind, minutes: Int, label: String = "") = viewModelScope.launch { c.growth.logActivity(kind, minutes, label) }
    fun addSkill(name: String) = viewModelScope.launch { c.growth.addSkill(name) }
    fun deleteSkill(id: Long) = viewModelScope.launch { c.growth.deleteSkill(id) }
    fun addGoal(title: String) = viewModelScope.launch { c.growth.addGoal(title) }
    fun removeGoal(id: Long) = viewModelScope.launch { c.growth.removeGoal(id) }
    fun setDone(goalId: Long, done: Boolean) = viewModelScope.launch { c.growth.setDone(goalId, done) }
}
