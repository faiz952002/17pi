package com.seventeenpi.core.call

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.seventeenpi.MainActivity
import com.seventeenpi.R
import com.seventeenpi.container
import com.seventeenpi.feature.talk.CallActivity
import com.seventeenpi.ui.i18n.tr

/** Keeps a ringing or running call alive, always with a visible notification, and only as long as the call lasts. */
class CallService : Service() {
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        if (i?.action == DECLINE) { container.calls.end(); return START_NOT_STICKY }
        val m = mode
        val n = CallAlerts.call(this, m?.name ?: "17π", m?.video ?: false, ringing = m?.ringing ?: true)
        runCatching {
            when {
                Build.VERSION.SDK_INT < 29 -> startForeground(ID, n)
                m == null || m.ringing -> startForeground(ID, n, if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE else 0)
                Build.VERSION.SDK_INT >= 30 -> startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or (if (m.camera) ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA else 0))
                else -> startForeground(ID, n, 0)
            }
        }.onFailure {
            Log.w("17piCall", "foreground", it)
            // e.g. microphone use not allowed from the background: still show the call
            runCatching { if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE) else startForeground(ID, n) }
        }
        instance = this
        if (m == null) quit()
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int) { quit() }

    private fun quit() { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
    override fun onDestroy() { if (instance === this) instance = null; super.onDestroy() }

    private class Mode(val name: String, val video: Boolean, val ringing: Boolean, val camera: Boolean)

    companion object {
        const val ID = 1760
        private const val DECLINE = "decline"
        @Volatile private var mode: Mode? = null
        @Volatile private var instance: CallService? = null

        private fun show(ctx: Context, m: Mode) {
            mode = m
            CallAlerts.channels(ctx)
            runCatching { ctx.startForegroundService(Intent(ctx, CallService::class.java)) }.onFailure {
                // Android may refuse a service from the background: the full-screen notification alone still rings
                runCatching { ctx.getSystemService(NotificationManager::class.java).notify(ID, CallAlerts.call(ctx, m.name, m.video, m.ringing)) }
            }
        }
        fun ringing(ctx: Context, name: String, video: Boolean) = show(ctx, Mode(name, video, ringing = true, camera = false))
        fun active(ctx: Context, name: String, camera: Boolean) = show(ctx, Mode(name, camera, ringing = false, camera = camera))
        fun stop(ctx: Context) {
            mode = null
            instance?.quit()
            ctx.getSystemService(NotificationManager::class.java).cancel(ID)
        }
        fun declineIntent(ctx: Context): PendingIntent =
            PendingIntent.getService(ctx, 61, Intent(ctx, CallService::class.java).setAction(DECLINE), PendingIntent.FLAG_IMMUTABLE)
    }
}

/** Call and message notifications. They show who it is from, never what a message says. */
object CallAlerts {
    private const val CALLS = "calls"
    private const val MESSAGES = "messages"

    fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CALLS, tr("Calls"), NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null); enableVibration(false)   // the app plays the phone's own ringtone itself
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        })
        nm.createNotificationChannel(NotificationChannel(MESSAGES, tr("Messages"), NotificationManager.IMPORTANCE_HIGH).apply { lockscreenVisibility = Notification.VISIBILITY_PRIVATE })
    }

    fun call(ctx: Context, name: String, video: Boolean, ringing: Boolean): Notification {
        channels(ctx)
        fun open(code: Int, answer: Boolean) = PendingIntent.getActivity(
            ctx, code, Intent(ctx, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(CallActivity.ANSWER, answer),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = tr(if (ringing) (if (video) "Incoming video call" else "Incoming voice call") else "Call in progress")
        val b = Notification.Builder(ctx, CALLS).setSmallIcon(R.drawable.ic_notification).setContentTitle(name).setContentText(text)
            .setOngoing(true).setCategory(Notification.CATEGORY_CALL).setContentIntent(open(62, false)).setColor(0xFF1247F0.toInt()).setVisibility(Notification.VISIBILITY_PUBLIC)
        if (ringing) b.setFullScreenIntent(open(63, false), true)
        val end = CallService.declineIntent(ctx)
        if (Build.VERSION.SDK_INT >= 31) {
            val who = Person.Builder().setName(name.ifBlank { "17π" }).setImportant(true).build()
            b.style = if (ringing) Notification.CallStyle.forIncomingCall(who, end, open(64, true)) else Notification.CallStyle.forOngoingCall(who, end)
            if (!ringing) b.setFullScreenIntent(open(63, false), false)
        } else {
            b.addAction(Notification.Action.Builder(null, tr(if (ringing) "Decline" else "Hang up"), end).build())
            if (ringing) b.addAction(Notification.Action.Builder(null, tr("Answer"), open(64, true)).build())
        }
        return b.build()
    }

    fun message(ctx: Context, fromId: String, name: String, missedCall: Boolean) {
        channels(ctx)
        val open = PendingIntent.getActivity(
            ctx, 65, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra(MainActivity.EXTRA_ROUTE, "community/chat/$fromId"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(ctx, MESSAGES).setSmallIcon(R.drawable.ic_notification).setContentTitle(name)
            .setContentText(tr(if (missedCall) "Missed call" else "Sent you a message")).setContentIntent(open).setAutoCancel(true).setColor(0xFF1247F0.toInt()).build()
        runCatching { ctx.getSystemService(NotificationManager::class.java).notify(fromId.hashCode(), n) }
    }
    fun clear(ctx: Context, fromId: String) { runCatching { ctx.getSystemService(NotificationManager::class.java).cancel(fromId.hashCode()) } }
}
