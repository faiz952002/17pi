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
            .setContentTitle(com.seventeenpi.ui.i18n.tr(title))
            .setContentText(com.seventeenpi.ui.i18n.tr(text))
            .setStyle(Notification.BigTextStyle().bigText(com.seventeenpi.ui.i18n.tr(text)))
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

    /** Porn protection is locked but Screen Guard was ended (by Android or from the screen-sharing chip). */
    fun lockedProtectionStopped(context: Context) {
        val start = PendingIntent.getActivity(
            context, 4,
            Intent(context, com.seventeenpi.feature.protection.screen.ScreenConsentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(context, CHANNEL_PROTECTION)
        else @Suppress("DEPRECATION") Notification.Builder(context)
        val text = "Screen capture was ended, so pictures and videos are not checked now. Tap to start Screen Guard again (choose Entire screen)."
        b.setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.seventeenpi.ui.i18n.tr("Porn protection stopped"))
            .setContentText(com.seventeenpi.ui.i18n.tr(text))
            .setStyle(Notification.BigTextStyle().bigText(com.seventeenpi.ui.i18n.tr(text)))
            .setContentIntent(start)
            .setAutoCancel(true)
            .setColor(0xFFB45309.toInt())
        runCatching { context.getSystemService(android.app.NotificationManager::class.java).notify(ID_SCREEN + 50, b.build()) }
    }
}
