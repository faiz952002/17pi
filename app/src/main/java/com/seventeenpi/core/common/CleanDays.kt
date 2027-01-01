package com.seventeenpi.core.common

import android.content.Context
import java.time.LocalDate

/** Clean-day record (this phone only): the day tracking began and the days a protection was turned off. */
object CleanDays {
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("clean_days", Context.MODE_PRIVATE)

    fun startDay(ctx: Context): Long {
        val p = prefs(ctx)
        if (!p.contains("start")) p.edit().putLong("start", LocalDate.now().toEpochDay()).apply()
        return p.getLong("start", LocalDate.now().toEpochDay())
    }

    fun slipDays(ctx: Context): Set<Long> = prefs(ctx).getStringSet("slips", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    @Synchronized fun slip(ctx: Context) {
        startDay(ctx)
        val p = prefs(ctx)
        val set = p.getStringSet("slips", emptySet()).orEmpty().toMutableSet()
        set += LocalDate.now().toEpochDay().toString()
        p.edit().putStringSet("slips", set).apply()
    }
}
