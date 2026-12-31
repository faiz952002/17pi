package com.seventeenpi.core.update

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import com.seventeenpi.R
import com.seventeenpi.container
import com.seventeenpi.core.common.Notifications

/** Android's answer to an update install. Not exported: only our own PendingIntent reaches it. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Android wants the user to confirm (e.g. the first self-update). Show its screen, or a
                // notification if 17π is in the background (Android blocks screens from the background).
                @Suppress("DEPRECATION")
                val confirm = (if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    else intent.getParcelableExtra(Intent.EXTRA_INTENT)) ?: return
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (runCatching { context.startActivity(confirm) }.isFailure || !isForeground()) notifyConfirm(context, confirm)
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // Android restarts the new version; BootReceiver resumes protection.
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                if (status != PackageInstaller.STATUS_FAILURE_ABORTED) {
                    context.container.updater.installFailed("Update was not installed${msg?.let { ": $it" } ?: "."}")
                } else {
                    context.container.updater.installFailed("Update cancelled. You can try again any time.")
                }
            }
        }
    }

    private fun isForeground(): Boolean = runCatching {
        val info = android.app.ActivityManager.RunningAppProcessInfo()
        android.app.ActivityManager.getMyMemoryState(info)
        info.importance <= android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }.getOrDefault(false)

    private fun notifyConfirm(context: Context, confirm: Intent) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val pi = PendingIntent.getActivity(context, 4, confirm, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, Notifications.CHANNEL_UPDATES) else @Suppress("DEPRECATION") Notification.Builder(context)
        val n = b.setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.seventeenpi.ui.i18n.tr("17π update is ready"))
            .setContentText(com.seventeenpi.ui.i18n.tr("Tap to finish installing. Your data stays."))
            .setContentIntent(pi).setAutoCancel(true).setColor(0xFF8B5CF6.toInt()).build()
        context.getSystemService(NotificationManager::class.java).notify(UpdateWorker.ID_UPDATE, n)
    }
}
