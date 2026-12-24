package com.seventeenpi.engine.billing

/*
 * 17π subscription rules (Dec 2026): the whole app, ₹29 per month, first 7 days free.
 * Pure logic so it is unit-tested. Payment itself is confirmed only by the 17π server
 * (Razorpay signature check); the app never decides on its own that someone has paid.
 */

/** What the phone knows. Times in epoch milliseconds. */
data class EntitlementRecord(
    val trialStartedAt: Long,
    /** End of the paid period as confirmed by the server, or null if never paid. */
    val paidUntil: Long? = null,
    /** Latest time ever seen on this phone; protects the trial against setting the clock back. */
    val maxSeenAt: Long = trialStartedAt,
)

sealed interface Access {
    val allowed: Boolean
    data class Trial(val daysLeft: Int) : Access { override val allowed = true }
    data class Paid(val until: Long) : Access { override val allowed = true }
    /** Payment is late (renewal failed): still usable for a few days. */
    data class Grace(val daysLeft: Int) : Access { override val allowed = true }
    data object Expired : Access { override val allowed = false }
}

object Subscription {
    const val PRICE_INR = 29
    const val TRIAL_DAYS = 7
    const val GRACE_DAYS = 3
    private const val DAY = 24L * 60 * 60 * 1000

    /** Effective "now": never earlier than the latest time this phone has seen. */
    fun effectiveNow(record: EntitlementRecord, now: Long): Long = maxOf(now, record.maxSeenAt)

    fun access(record: EntitlementRecord, now: Long): Access {
        val t = effectiveNow(record, now)
        val paid = record.paidUntil
        if (paid != null && t < paid) return Access.Paid(paid)
        if (paid != null && t < paid + GRACE_DAYS * DAY) return Access.Grace(daysLeft(paid + GRACE_DAYS * DAY - t))
        val trialEnd = record.trialStartedAt + TRIAL_DAYS * DAY
        if (t < trialEnd) return Access.Trial(daysLeft(trialEnd - t))
        return Access.Expired
    }

    /** Records the time just seen (call on every app start). */
    fun seen(record: EntitlementRecord, now: Long): EntitlementRecord =
        if (now > record.maxSeenAt) record.copy(maxSeenAt = now) else record

    private fun daysLeft(ms: Long): Int = ((ms + DAY - 1) / DAY).toInt()
}
