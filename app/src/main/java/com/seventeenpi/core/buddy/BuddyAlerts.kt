package com.seventeenpi.core.buddy

import android.content.Context
import android.os.SystemClock
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.seventeenpi.container
import java.time.LocalDate

/**
 * Accountability buddy alerts. Each alert is a fixed code (and a count) sent to the person's accepted buddies
 * through the 17π community. Never a website, app name or picture. Sent when the phone is online.
 */
object BuddyAlerts {
    const val WEBSITE_OFF = "website_off"
    const val SCREEN_OFF = "screen_off"
    const val BLOCKER_OFF = "blocker_off"
    const val UNLOCK_REQUESTED = "unlock_requested"
    const val LOCK_OFF = "lock_off"
    const val BLOCKED_TRIES = "blocked_tries"

    /** Hindi + English text the buddy sees. */
    fun text(code: String?, amount: Int?): String = when (code) {
        WEBSITE_OFF -> "turned off website protection (website protection band kiya)"
        SCREEN_OFF -> "stopped Screen Guard (Screen Guard band kiya)"
        BLOCKER_OFF -> "turned off the app and Shorts/Reels blocker (blocker band kiya)"
        UNLOCK_REQUESTED -> "asked to unlock porn protection; it opens after the chosen wait (unlock maanga)"
        LOCK_OFF -> "turned off the porn protection lock (lock hataya)"
        BLOCKED_TRIES -> "tried to open blocked content ${amount ?: 0} times today (aaj ${amount ?: 0} baar blocked cheez kholne ki koshish)"
        else -> "sent an alert"
    }

    fun send(ctx: Context, code: String, amount: Int = 0) {
        // a protection was turned off: today is not a clean day (asking to unlock or blocked tries are not)
        if (code == WEBSITE_OFF || code == SCREEN_OFF || code == BLOCKER_OFF || code == LOCK_OFF) com.seventeenpi.core.common.CleanDays.slip(ctx)
        val req = OneTimeWorkRequestBuilder<BuddyAlertWorker>()
            .setInputData(workDataOf("code" to code, "amount" to amount))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(ctx.applicationContext).enqueue(req)
    }

    // Blocked tries: counted at most once every 30 s (one page can ask for many blocked names), sent at 3, 10, 30, 100.
    private var day: LocalDate? = null
    private var tries = 0
    private var lastTryAt = Long.MIN_VALUE / 2
    private val thresholds = setOf(3, 10, 30, 100)

    @Synchronized fun blockedTry(ctx: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastTryAt < 30_000) return
        lastTryAt = now
        val today = LocalDate.now()
        if (day != today) { day = today; tries = 0 }
        tries++
        if (tries in thresholds) send(ctx, BLOCKED_TRIES, tries)
    }
}

class BuddyAlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val code = inputData.getString("code") ?: return Result.success()
        val community = applicationContext.container.community
        if (!community.isSignedIn()) return Result.success() // no community account: no buddies to tell
        return runCatching { community.sendBuddyAlert(code, inputData.getInt("amount", 0)) }
            .fold({ Result.success() }, { if (runAttemptCount < 5) Result.retry() else Result.success() })
    }
}
