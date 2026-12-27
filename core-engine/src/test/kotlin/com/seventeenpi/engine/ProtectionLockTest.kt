package com.seventeenpi.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProtectionLockTest {
    private val h = 60L * 60 * 1000

    @Test fun `not locked - may turn off at any time`() {
        assertTrue(ProtectionLock().mayTurnOff(now = 0))
        assertNull(ProtectionLock().waitLeft(0))
    }

    @Test fun `locked without a request - never`() {
        val l = ProtectionLock(locked = true)
        assertFalse(l.mayTurnOff(now = 10 * 365 * 24 * h))
        assertNull(l.waitLeft(5))
    }

    @Test fun `request - only after 24 hours`() {
        val l = ProtectionLock(locked = true, releaseRequestedAt = 1_000 * h)
        assertFalse(l.mayTurnOff(now = 1_000 * h + 23 * h))
        assertEquals(h, l.waitLeft(1_000 * h + 23 * h))
        assertTrue(l.mayTurnOff(now = 1_000 * h + 24 * h))
        assertEquals(0, l.waitLeft(1_000 * h + 30 * h))
    }

    @Test fun `a clock set back does not shorten or undo the wait`() {
        val l = ProtectionLock(locked = true, releaseRequestedAt = 1_000 * h)
        // the clock was moved back, but the app has already seen a later time
        assertTrue(l.mayTurnOff(now = 900 * h, maxSeenAt = 1_025 * h))
        // the clock moved forward is still the latest time seen: honest limit, the wait is at least asked for
        assertFalse(l.mayTurnOff(now = 1_001 * h, maxSeenAt = 1_001 * h))
    }

    @Test fun `blur strengths follow the owner's rules`() {
        fun d(level: ProtectionLevel, e: Float, s: Float) = ImageDecision(level, ContentScores(e, s, 1f - e - s), "")
        assertNull(BlurStrength.of(d(ProtectionLevel.ALLOW, 0.1f, 0.1f)))
        assertEquals(BlurStrength.HIGH, BlurStrength.of(d(ProtectionLevel.BLOCK, 0.9f, 0.05f)))
        assertEquals(BlurStrength.MEDIUM, BlurStrength.of(d(ProtectionLevel.BLUR, 0.6f, 0.2f)), "explicit: always a strong blur")
        assertEquals(BlurStrength.LOW, BlurStrength.of(d(ProtectionLevel.BLUR, 0.1f, 0.88f)), "revealing only: a light blur")
    }
}
