package com.seventeenpi.ui.components

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Theme (dark navy or light) and app language (English or Hindi). Saved on this phone; screens redraw at once. */
object Appearance {
    var light by mutableStateOf(false)
        private set
    var hindi by mutableStateOf(false)
        private set

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("appearance", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        val p = prefs(ctx)
        light = p.getBoolean("light", false)
        hindi = p.getBoolean("hindi", false)
    }

    fun setLight(ctx: Context, on: Boolean) { light = on; prefs(ctx).edit().putBoolean("light", on).apply() }
    fun setHindi(ctx: Context, on: Boolean) { hindi = on; prefs(ctx).edit().putBoolean("hindi", on).apply() }
}
