package com.seventeenpi.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectionLockTest {
    private val h = 60L * 60 * 1000

    @Test fun notLockedMayTurnOffAnyTime() {
        assertTrue(ProtectionLock().mayTurnOff(now = 0))
        assertNull(ProtectionLock().waitLeft(0))
    }

    @Test fun lockedWithoutRequestNever() {
        val l = ProtectionLock(locked = true)
        assertFalse(l.mayTurnOff(now = 10 * 365 * 24 * h))
        assertNull(l.waitLeft(5))
    }

    @Test fun requestOnlyAfter24Hours() {
        val l = ProtectionLock(locked = true, releaseRequestedAt = 1_000 * h)
        assertFalse(l.mayTurnOff(now = 1_000 * h + 23 * h))
        assertEquals(h, l.waitLeft(1_000 * h + 23 * h))
        assertTrue(l.mayTurnOff(now = 1_000 * h + 24 * h))
        assertEquals(0L, l.waitLeft(1_000 * h + 30 * h))
    }

    @Test fun clockSetBackDoesNotShortenWait() {
        val l = ProtectionLock(locked = true, releaseRequestedAt = 1_000 * h)
        // the clock was moved back, but the app has already seen a later time
        assertTrue(l.mayTurnOff(now = 900 * h, maxSeenAt = 1_025 * h))
        // the clock moved forward is still the latest time seen: honest limit, the wait is at least asked for
        assertFalse(l.mayTurnOff(now = 1_001 * h, maxSeenAt = 1_001 * h))
    }

    @Test fun blurStrengthsFollowOwnersRules() {
        fun d(level: ProtectionLevel, e: Float, s: Float) = ImageDecision(level, ContentScores(e, s, 1f - e - s), "")
        assertNull(BlurStrength.of(d(ProtectionLevel.ALLOW, 0.1f, 0.1f)))
        assertEquals(BlurStrength.HIGH, BlurStrength.of(d(ProtectionLevel.BLOCK, 0.9f, 0.05f)))
        assertEquals("explicit: always a strong blur", BlurStrength.MEDIUM, BlurStrength.of(d(ProtectionLevel.BLUR, 0.6f, 0.2f)))
        assertEquals("revealing only: a light blur", BlurStrength.LOW, BlurStrength.of(d(ProtectionLevel.BLUR, 0.1f, 0.88f)))
    }

    @Test fun longerWaitsTakeLonger() {
        val d = ProtectionLock.DAY_MS
        val l = ProtectionLock(locked = true, releaseRequestedAt = 1_000, waitDays = 90)
        assertEquals(false, l.mayTurnOff(1_000 + 89 * d))
        assertEquals(true, l.mayTurnOff(1_000 + 90 * d))
    }

    @Test fun whileLockedTheWaitCanOnlyGrow() {
        val l = ProtectionLock(locked = true, waitDays = 7)
        assertEquals(30, l.withWait(30)?.waitDays)
        assertEquals(null, l.withWait(1))
        assertEquals(1, ProtectionLock(locked = false, waitDays = 7).withWait(1)?.waitDays)
    }

    @Test fun oddDaysBecomeTheNextChoice() {
        assertEquals(7, ProtectionLock.normalizeDays(3))
        assertEquals(90, ProtectionLock.normalizeDays(500))
        assertEquals(1, ProtectionLock.normalizeDays(0))
    }
}
