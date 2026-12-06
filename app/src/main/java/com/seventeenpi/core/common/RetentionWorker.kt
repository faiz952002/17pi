package com.seventeenpi.core.common

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.seventeenpi.container
import java.util.concurrent.TimeUnit

/**
 * Data minimisation: once a day, deletes protection statistics older than
 * [RETENTION_DAYS]. Runs only when the battery is not low.
 */
class RetentionWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(RETENTION_DAYS)
        applicationContext.container.database.events().deleteOlderThan(cutoff)
        return Result.success()
    }

    companion object {
        const val RETENTION_DAYS = 90L
        private const val NAME = "stats-retention"

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<RetentionWorker>(1, TimeUnit.DAYS)
                .setConstraints(androidx.work.Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
