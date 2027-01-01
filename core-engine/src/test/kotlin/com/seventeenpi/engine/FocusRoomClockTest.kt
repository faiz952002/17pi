package com.seventeenpi.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FocusRoomClockTest {
    @Test fun sameTimerOnAPhoneWithAWrongClock() {
        val start = 1_000_000L
        val server = start + 60_000          // 1 min into a 25 min run
        val phone = server - 300_000         // phone clock 5 min behind
        val off = FocusRoomClock.offset(server, phone)
        assertEquals(24 * 60_000L, FocusRoomClock.leftMs(start, 25, phone, off))
    }

    @Test fun notStartedAndEnded() {
        assertNull(FocusRoomClock.leftMs(null, 25, 0, 0))
        assertEquals(0L, FocusRoomClock.leftMs(0, 25, 26 * 60_000L, 0))
    }

    @Test fun text() {
        assertEquals("24:05", FocusRoomClock.mmss(24 * 60_000L + 5_000))
        assertEquals("45 min", FocusRoomClock.hours(45))
        assertEquals("2 h 5 min", FocusRoomClock.hours(125))
        assertEquals("2 h", FocusRoomClock.hours(120))
        assertEquals("AB2CDE", FocusRoomClock.cleanCode(" ab2-c de0"))
    }
}
