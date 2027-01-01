package com.seventeenpi.core.common

import android.content.Context
import com.seventeenpi.engine.FocusRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Focus mode state (this phone only). The accessibility blocker reads it on each app switch. */
object FocusMode {
    data class State(
        val untilMs: Long = 0, val reason: String = "", val apps: Set<String> = FocusRules.suggested.toSet(), val duringPomodoro: Boolean = true,
        /** A strict focus session (3.): its own block set, subject and start; Pomodoro and SOS leave it alone. */
        val session: Boolean = false, val strict: Boolean = false, val subject: String = "", val startedMs: Long = 0,
        val sessionApps: Set<String> = emptySet(), val allowed: Set<String>? = null,
    ) {
        fun sessionOn(now: Long = System.currentTimeMillis()) = session && untilMs > now
        /** The apps paused now: a session's own set, else the chosen distracting apps. */
        val paused: Set<String> get() = if (session) sessionApps else apps
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state
    @Volatile private var loaded = false

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("focus_mode", Context.MODE_PRIVATE)

    fun load(ctx: Context): State {
        if (!loaded) {
            val p = prefs(ctx)
            _state.value = State(
                p.getLong("until", 0), p.getString("reason", "") ?: "", p.getStringSet("apps", null) ?: FocusRules.suggested.toSet(), p.getBoolean("pomodoro", true),
                p.getBoolean("session", false), p.getBoolean("strict", false), p.getString("subject", "") ?: "", p.getLong("started", 0),
                p.getStringSet("session_apps", null) ?: emptySet(), p.getStringSet("allowed", null),
            )
            loaded = true
        }
        return _state.value
    }

    @Synchronized private fun save(ctx: Context, s: State) {
        _state.value = s
        prefs(ctx).edit().putLong("until", s.untilMs).putString("reason", s.reason).putStringSet("apps", s.apps).putBoolean("pomodoro", s.duringPomodoro)
            .putBoolean("session", s.session).putBoolean("strict", s.strict).putString("subject", s.subject).putLong("started", s.startedMs)
            .putStringSet("session_apps", s.sessionApps).also { e -> if (s.allowed != null) e.putStringSet("allowed", s.allowed) }.apply()
    }

    fun start(ctx: Context, minutes: Int, reason: String) { val s = load(ctx); if (!s.sessionOn()) save(ctx, s.copy(untilMs = System.currentTimeMillis() + minutes * 60_000L, reason = reason)) }
    fun stop(ctx: Context) { val s = load(ctx); if (!s.sessionOn()) save(ctx, s.copy(untilMs = 0, reason = "")) }
    fun setApps(ctx: Context, apps: Set<String>) = save(ctx, load(ctx).copy(apps = apps))
    fun setDuringPomodoro(ctx: Context, on: Boolean) = save(ctx, load(ctx).copy(duringPomodoro = on))
    fun setAllowed(ctx: Context, allowed: Set<String>) = save(ctx, load(ctx).copy(allowed = allowed))

    fun startSession(ctx: Context, minutes: Int, subject: String, strict: Boolean, block: Set<String>) {
        val now = System.currentTimeMillis()
        save(ctx, load(ctx).copy(untilMs = now + minutes * 60_000L, reason = com.seventeenpi.engine.StrictFocus.clean(subject), session = true, strict = strict,
            subject = com.seventeenpi.engine.StrictFocus.clean(subject), startedMs = now, sessionApps = block))
    }

    /** Ends a session (now, or after its time ran out) and returns (log label, minutes) once; null when none is waiting. */
    fun settle(ctx: Context, early: Boolean = false): Pair<String, Int>? {
        val s = load(ctx)
        val now = System.currentTimeMillis()
        if (!s.session || (!early && s.untilMs > now)) return null
        val minutes = com.seventeenpi.engine.StrictFocus.minutesDone(s.startedMs, s.untilMs, now)
        save(ctx, s.copy(untilMs = 0, reason = "", session = false, strict = false, startedMs = 0, sessionApps = emptySet()))
        return com.seventeenpi.engine.StrictFocus.label(s.subject, early && s.untilMs > now) to minutes
    }
}
