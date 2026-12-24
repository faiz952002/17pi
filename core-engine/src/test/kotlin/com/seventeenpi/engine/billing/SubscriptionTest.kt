package com.seventeenpi.engine.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionTest {
    private val day = 24L * 60 * 60 * 1000
    private val start = 1_000_000L * day

    @Test fun sevenDayTrial() {
        val r = EntitlementRecord(trialStartedAt = start)
        assertEquals(Access.Trial(7), Subscription.access(r, start))
        assertEquals(Access.Trial(1), Subscription.access(r, start + 6 * day + 1))
        assertEquals(Access.Expired, Subscription.access(r, start + 7 * day))
        assertFalse(Subscription.access(r, start + 8 * day).allowed)
    }

    @Test fun settingTheClockBackDoesNotExtendTheTrial() {
        val r = Subscription.seen(EntitlementRecord(trialStartedAt = start), start + 10 * day)
        assertEquals(Access.Expired, Subscription.access(r, start + 1 * day))
    }

    @Test fun paidThenGraceThenExpired() {
        val paidUntil = start + 37 * day
        val r = EntitlementRecord(trialStartedAt = start, paidUntil = paidUntil)
        assertEquals(Access.Paid(paidUntil), Subscription.access(r, start + 20 * day))
        assertEquals(Access.Grace(3), Subscription.access(r, paidUntil))
        assertTrue(Subscription.access(r, paidUntil + 2 * day).allowed)
        assertEquals(Access.Expired, Subscription.access(r, paidUntil + 3 * day))
    }

    @Test fun paymentDuringTrialCountsAsPaid() {
        val r = EntitlementRecord(trialStartedAt = start, paidUntil = start + 30 * day)
        assertEquals(Access.Paid(start + 30 * day), Subscription.access(r, start + day))
    }
}
