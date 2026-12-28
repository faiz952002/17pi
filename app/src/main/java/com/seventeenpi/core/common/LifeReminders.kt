package com.seventeenpi.core.common

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.seventeenpi.MainActivity
import com.seventeenpi.R
import com.seventeenpi.container
import com.seventeenpi.engine.growth.Days
import com.seventeenpi.engine.growth.Recurrence
import com.seventeenpi.engine.growth.TaskRules
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Optional Personal Development reminders (habits with a time, tasks with a time, the journal). Checked about every
 * 15 minutes, so a reminder may come a few minutes late. At most one notification per item per day, at most 6 a day
 * in total, and each kind can be turned off in Personal Development → Settings.
 */
object LifeReminders {
    const val CHANNEL = "growth_reminders"
    private const val NAME = "life-reminders"
    internal const val MAX_PER_DAY = 6

    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<LifeReminderWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(ctx.applicationContext).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    internal fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Personal Development reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Habit, task and journal reminders you set in Personal Development."
            },
        )
    }

    internal fun notify(ctx: Context, id: Int, title: String, text: String) {
        ensureChannel(ctx)
        val open = PendingIntent.getActivity(ctx, 9, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(ctx, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(ctx)
        b.setSmallIcon(R.drawable.ic_notification).setContentTitle(title).setContentText(text).setContentIntent(open).setAutoCancel(true)
        runCatching { ctx.getSystemService(NotificationManager::class.java).notify(id, b.build()) }
    }
}

class LifeReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val prefs = ctx.getSharedPreferences("life_reminders_state", Context.MODE_PRIVATE)
        val today = LocalDate.now().toEpochDay()
        val now = LocalTime.now().let { it.hour * 60 + it.minute }
        val sentKey = "sent_$today"
        val sent = prefs.getStringSet(sentKey, emptySet())!!.toMutableSet()
        if (prefs.getLong("day", -1) != today) prefs.edit().clear().putLong("day", today).apply()
        val v = ctx.container.lifePrefs.values.value
        val life = ctx.container.life
        val due = ArrayList<Triple<String, String, String>>() // key, title, text

        if (v.remindHabits) {
            val checks = life.habitChecks(today, today).first().map { it.habitId }.toSet()
            life.habits.first().filter { h -> h.reminderMin != null && h.reminderMin <= now && Days.isOn(h.mask, today) && h.id !in checks }
                .forEach { h -> due += Triple("h${h.id}", h.name, if (h.reduce) "A gentle check-in: you can do this today." else "Time for your habit. Tick it in 17π when done.") }
        }
        if (v.remindTasks) {
            val done = life.taskDone(today, today).first().map { it.taskId }.toSet()
            life.tasks.first().filter { t ->
                val rec = runCatching { Recurrence.valueOf(t.recurrence) }.getOrDefault(Recurrence.NONE)
                t.dueMin != null && t.dueMin <= now && t.id !in done &&
                    (if (rec == Recurrence.NONE) !t.doneOneOff && t.dueDay == today else TaskRules.isDue(today, t.startDay, rec, t.dueDay, false))
            }.forEach { t -> due += Triple("t${t.id}", t.title, "Task reminder") }
        }
        if (v.remindJournal && v.journalReminderMin <= now && life.journalFor(today) == null) due += Triple("journal", "Daily journal", "Two minutes to look back at your day?")

        due.filter { it.first !in sent }.take((LifeReminders.MAX_PER_DAY - sent.size).coerceAtLeast(0)).forEach { (key, title, text) ->
            LifeReminders.notify(ctx, 5000 + (key.hashCode() and 0xFFF), title, text)
            sent += key
        }
        prefs.edit().putLong("day", today).putStringSet(sentKey, sent).apply()
        return Result.success()
    }
}
