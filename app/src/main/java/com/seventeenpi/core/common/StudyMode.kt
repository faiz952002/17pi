package com.seventeenpi.core.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.seventeenpi.engine.YouTubeStudy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** YouTube study mode switch (this phone only) and the one-time pass the study search gives. */
object StudyMode {
    private val _on = MutableStateFlow(false)
    val on: StateFlow<Boolean> = _on
    @Volatile private var loaded = false
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("yt_study", Context.MODE_PRIVATE)

    fun isOn(ctx: Context): Boolean { if (!loaded) { _on.value = prefs(ctx).getBoolean("on", false); loaded = true }; return _on.value }
    fun set(ctx: Context, v: Boolean) { prefs(ctx).edit().putBoolean("on", v).apply(); _on.value = v; loaded = true }
    fun passUntil(ctx: Context): Long = prefs(ctx).getLong("pass", 0)

    /** Opens YouTube search results for [q] and lets that one YouTube visit through. */
    fun search(ctx: Context, q: String): Boolean {
        val query = YouTubeStudy.query(q)
        if (query.isEmpty()) return false
        prefs(ctx).edit().putLong("pass", System.currentTimeMillis() + YouTubeStudy.PASS_MS).apply()
        val url = Uri.parse(YouTubeStudy.searchUrl(query))
        val inApp = Intent(Intent.ACTION_VIEW, url).setPackage(YouTubeStudy.PKG).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { ctx.startActivity(inApp); true }.getOrElse {
            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
        }
    }
}
