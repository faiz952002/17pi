package com.seventeenpi.core.common

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import com.seventeenpi.engine.screentime.AppTime
import com.seventeenpi.engine.screentime.ScreenTimeMath
import com.seventeenpi.engine.screentime.UsageEvent
import java.util.Calendar

/**
 * Screen time from Android's own usage records ("Usage access", granted by the person in Android settings).
 * Read on the phone only; nothing is stored or sent. The home screen and the system bars are not counted.
 */
object ScreenTime {
    fun hasAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun settingsIntent(ctx: Context): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun dayStart(daysAgo: Int, now: Long = System.currentTimeMillis()): Long = Calendar.getInstance().apply {
        timeInMillis = now; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, -daysAgo)
    }.timeInMillis

    private fun ignored(ctx: Context): Set<String> {
        val home = ctx.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0).map { it.activityInfo.packageName }
        return (home + listOf("com.android.systemui", "android")).toSet()
    }

    /** Each app's time on screen on the day [daysAgo] days back (0 = today, up to now). */
    fun day(ctx: Context, daysAgo: Int, now: Long = System.currentTimeMillis()): List<AppTime> {
        if (!hasAccess(ctx)) return emptyList()
        val usm = ctx.getSystemService(UsageStatsManager::class.java) ?: return emptyList()
        val from = dayStart(daysAgo, now); val to = dayStart(daysAgo - 1, now)
        val list = ArrayList<UsageEvent>()
        val ev = runCatching { usm.queryEvents(from - 6 * 3_600_000L, minOf(to, now)) }.getOrNull() ?: return emptyList()
        val e = UsageEvents.Event()
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            @Suppress("DEPRECATION")
            when (e.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> list += UsageEvent(e.packageName, e.timeStamp, true)
                UsageEvents.Event.MOVE_TO_BACKGROUND -> list += UsageEvent(e.packageName, e.timeStamp, false)
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> list += UsageEvent("\u0000screen-off", e.timeStamp, true)   // screen off ends the app in front
            }
        }
        return ScreenTimeMath.perApp(list, from, to, now, ignored(ctx) + "\u0000screen-off")
    }
}
