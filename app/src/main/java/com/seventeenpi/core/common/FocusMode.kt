package com.seventeenpi.core.common

import android.content.Context
import com.seventeenpi.engine.FocusRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Focus mode state (this phone only). The accessibility blocker reads it on each app switch. */
object FocusMode {
    data class State(val untilMs: Long = 0, val reason: String = "", val apps: Set<String> = FocusRules.suggested.toSet(), val duringPomodoro: Boolean = true)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state
    @Volatile private var loaded = false

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("focus_mode", Context.MODE_PRIVATE)

    fun load(ctx: Context): State {
        if (!loaded) {
            val p = prefs(ctx)
            _state.value = State(p.getLong("until", 0), p.getString("reason", "") ?: "", p.getStringSet("apps", null) ?: FocusRules.suggested.toSet(), p.getBoolean("pomodoro", true))
            loaded = true
        }
        return _state.value
    }

    private fun save(ctx: Context, s: State) {
        _state.value = s
        prefs(ctx).edit().putLong("until", s.untilMs).putString("reason", s.reason).putStringSet("apps", s.apps).putBoolean("pomodoro", s.duringPomodoro).apply()
    }

    fun start(ctx: Context, minutes: Int, reason: String) { val s = load(ctx); save(ctx, s.copy(untilMs = System.currentTimeMillis() + minutes * 60_000L, reason = reason)) }
    fun stop(ctx: Context) { save(ctx, load(ctx).copy(untilMs = 0, reason = "")) }
    fun setApps(ctx: Context, apps: Set<String>) = save(ctx, load(ctx).copy(apps = apps))
    fun setDuringPomodoro(ctx: Context, on: Boolean) = save(ctx, load(ctx).copy(duringPomodoro = on))
}
