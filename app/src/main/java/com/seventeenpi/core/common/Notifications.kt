package com.seventeenpi.core.common

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.seventeenpi.MainActivity
import com.seventeenpi.R

/**
 * Protection notifications. They never include images, thumbnails, domains or
 * any detail of what was blocked.
 */
object Notifications {
    const val CHANNEL_PROTECTION = "protection"
    const val CHANNEL_UPDATES = "updates"
    const val ID_VPN = 1701
    const val ID_SCREEN = 1702

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(
            CHANNEL_PROTECTION,
            context.getString(R.string.channel_protection),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.channel_protection_desc)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        nm.createNotificationChannel(ch)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_UPDATES, "App updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Tells you when a new version of 17π is available."
            },
        )
    }

    fun protection(
        context: Context,
        title: String,
        text: String,
        stopIntent: PendingIntent? = null,
        extra: Pair<String, PendingIntent>? = null,
    ): Notification {
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, CHANNEL_PROTECTION)
        } else {
            @Suppress("DEPRECATION") Notification.Builder(context)
        }
        b.setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setOngoing(true)
            .setColor(0xFF1F7A4D.toInt())
            .setVisibility(Notification.VISIBILITY_PRIVATE)
        if (stopIntent != null) {
            b.addAction(Notification.Action.Builder(null, context.getString(R.string.stop), stopIntent).build())
        }
        if (extra != null) b.addAction(Notification.Action.Builder(null, extra.first, extra.second).build())
        return b.build()
    }
}
