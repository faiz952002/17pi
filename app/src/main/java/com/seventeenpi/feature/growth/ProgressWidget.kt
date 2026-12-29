package com.seventeenpi.feature.growth

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.seventeenpi.MainActivity
import com.seventeenpi.R
import com.seventeenpi.container
import com.seventeenpi.engine.growth.Days
import com.seventeenpi.engine.growth.HabitStats
import com.seventeenpi.engine.growth.Recurrence
import com.seventeenpi.engine.growth.TaskRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Home-screen widget: today's progress, habits, tasks, best streak and the next task — from recorded data only. */
class ProgressWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch { try { updateAll(context) } finally { pending.finish() } }
    }

    companion object {
        suspend fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, ProgressWidget::class.java))
            if (ids.isEmpty()) return
            val life = ctx.container.life
            val today = life.today()
            val habits = life.habits.first().filter { Days.isOn(it.mask, today) }
            val all = life.habits.first()
            val checks = life.habitChecks(today - 400, today).first().groupBy { it.habitId }.mapValues { e -> e.value.map { it.day }.toSet() }
            val done = life.taskDone(today, today).first().map { it.taskId }.toSet()
            val tasks = life.tasks.first().filter { t ->
                val rec = runCatching { Recurrence.valueOf(t.recurrence) }.getOrDefault(Recurrence.NONE)
                if (rec == Recurrence.NONE) (!t.doneOneOff && (t.dueDay == null || t.dueDay <= today)) || t.id in done
                else TaskRules.isDue(today, t.startDay, rec, t.dueDay, false)
            }
            val hDone = habits.count { today in (checks[it.id] ?: emptySet()) }
            val tDone = tasks.count { it.id in done }
            val total = habits.size + tasks.size
            val pct = if (total == 0) "—" else "${100 * (hDone + tDone) / total}%"
            val streak = all.maxOfOrNull { HabitStats.streak(today, it.createdDay, it.mask, checks[it.id] ?: emptySet()) } ?: 0
            val next = tasks.firstOrNull { it.id !in done }?.title
            val open = PendingIntent.getActivity(ctx, 81, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, "life/habits")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val sos = PendingIntent.getActivity(ctx, 82, SosActivity.intent(ctx), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            ids.forEach { id ->
                val v = RemoteViews(ctx.packageName, R.layout.widget_progress)
                v.setTextViewText(R.id.widget_percent, pct)
                v.setTextViewText(R.id.widget_line, "Habits $hDone/${habits.size} · Tasks $tDone/${tasks.size} · Streak $streak")
                v.setTextViewText(R.id.widget_next, next?.let { "Next: $it" } ?: if (total == 0) "Add a habit or task in 17π" else "All done for today 🎉")
                v.setOnClickPendingIntent(R.id.widget_root, open)
                v.setOnClickPendingIntent(R.id.widget_sos, sos)
                mgr.updateAppWidget(id, v)
            }
        }
    }
}
