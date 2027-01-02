package com.seventeenpi.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallTextTest {
    @Test fun finishedCallShowsItsLength() {
        val l = CallText.parse("video:ended:65", mine = true)!!
        assertTrue(l.video); assertEquals("Video call", l.label); assertEquals("1:05", l.time)
        assertEquals("1:02:05", CallText.clock(3725)); assertEquals("0:00", CallText.clock(-3))
    }

    @Test fun missedIsOnlyMissedForTheOtherPerson() {
        assertTrue(CallText.parse("voice:missed:0", mine = false)!!.missed)
        assertEquals("Voice call: no answer", CallText.parse("voice:missed:0", mine = true)!!.label)
        assertNull(CallText.parse("hello", mine = true)); assertNull(CallText.parse("a:b:c", mine = true))
    }

    @Test fun pollingIsGentle() {
        assertTrue(ContactPolling.shouldAsk(open = true, screenOn = true, pushWorks = true))
        assertFalse(ContactPolling.shouldAsk(open = false, screenOn = false, pushWorks = false))
        assertFalse(ContactPolling.shouldAsk(open = false, screenOn = true, pushWorks = true))
        assertEquals(300_000L, ContactPolling.delayMs(true, true, false, failures = 3))
    }
}
