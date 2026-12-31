package com.seventeenpi.core.update

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.seventeenpi.MainActivity
import com.seventeenpi.R
import com.seventeenpi.container
import com.seventeenpi.core.common.Notifications
import java.util.concurrent.TimeUnit

/**
 * Once a day (on any network): is a newer 17π released? If "Update automatically" is on, it is downloaded,
 * verified (checksum + same signing key) and installed in the background. If Android needs a tap
 * (first time) or cannot install, one notification per version.
 */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        if (!c.updater.enabled || !c.settings.current().autoUpdateCheck) return Result.success()
        val s = c.updater.check()
        if (s is UpdateStatus.Available) {
            val r = c.updater.downloadAndInstall(s.manifest)
            val needsUser = r is UpdateStatus.NeedsInstallPermission || r is UpdateStatus.Failed
            if (needsUser && c.settings.current().lastNotifiedUpdate < s.manifest.versionCode) {
                notify(applicationContext, s.manifest.versionName)
                c.settings.setLastNotifiedUpdate(s.manifest.versionCode)
            }
        }
        return Result.success()
    }

    companion object {
        private const val NAME = "update-check"
        const val ID_UPDATE = 1703
        const val EXTRA_OPEN_UPDATE = "open_update"

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun notify(context: Context, versionName: String) {
            if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            val open = PendingIntent.getActivity(
                context, 3,
                Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN_UPDATE, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, Notifications.CHANNEL_UPDATES) else @Suppress("DEPRECATION") Notification.Builder(context)
            val n = b.setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(com.seventeenpi.ui.i18n.tr("17π update available"))
                .setContentText(com.seventeenpi.ui.i18n.tr("Version $versionName is ready. Tap to update — your data stays."))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setColor(0xFF8B5CF6.toInt())
                .build()
            context.getSystemService(NotificationManager::class.java).notify(ID_UPDATE, n)
        }
    }
}
