package com.seventeenpi.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockScheduleTest {
    private fun t(h: Int, m: Int = 0) = h * 60 + m
    private val yt = "com.google.android.youtube"

    @Test fun dayWindow() {
        val s = BlockSchedule(1, "Study", t(9), t(17), days = setOf(1, 2, 3, 4, 5), apps = setOf(yt))
        assertTrue(s.isActive(1, t(9)))
        assertTrue(s.isActive(5, t(16, 59)))
        assertFalse(s.isActive(1, t(17)))
        assertFalse(s.isActive(6, t(12)))
    }

    @Test fun nightWindowBelongsToStartDay() {
        val s = BlockSchedule(1, "Night", t(22), t(6), days = setOf(5)) // Friday night
        assertTrue(s.isActive(5, t(23)))
        assertTrue(s.isActive(6, t(5, 59))) // Saturday early morning
        assertFalse(s.isActive(6, t(6)))
        assertFalse(s.isActive(4, t(23)))
        assertFalse(s.isActive(5, t(3))) // Friday early morning belongs to Thursday night
    }

    @Test fun sundayNightRunsIntoMonday() {
        val s = BlockSchedule(1, "Night", t(22), t(6), days = setOf(7))
        assertTrue(s.isActive(1, t(2)))
    }

    @Test fun equalTimesMeanAllDay() {
        val s = BlockSchedule(1, "All day", 0, 0, days = setOf(3))
        assertTrue(s.isActive(3, t(0)))
        assertTrue(s.isActive(3, t(23, 59)))
        assertFalse(s.isActive(4, t(0)))
    }

    @Test fun turnedOffScheduleNeverActive() {
        assertFalse(BlockSchedule(1, "x", 0, 0, enabled = false).isActive(1, 0))
    }

    @Test fun activeBlocksCombineAlwaysAndSchedules() {
        val night = BlockSchedule(1, "Night", t(22), t(6), shortForms = setOf(ShortForm.INSTAGRAM_REELS), apps = setOf(yt))
        val a = ActiveBlocks.at(2, t(23), setOf(ShortForm.YOUTUBE_SHORTS), listOf(night))
        assertEquals(ShortForm.entries.toSet(), a.shortForms)
        assertEquals(setOf(yt), a.apps)
        assertEquals(t(6), a.untilMin)
        val day = ActiveBlocks.at(2, t(12), setOf(ShortForm.YOUTUBE_SHORTS), listOf(night))
        assertEquals(setOf(ShortForm.YOUTUBE_SHORTS), day.shortForms)
        assertTrue(day.apps.isEmpty())
    }

    @Test fun encodeDecodeRoundTrip() {
        val list = listOf(
            BlockSchedule(7, "Night\tfocus", t(22, 30), t(6), setOf(1, 7), setOf(ShortForm.YOUTUBE_SHORTS), setOf(yt, "com.instagram.android")),
            BlockSchedule(8, "Off", t(9), t(10), enabled = false),
        )
        val back = BlockSchedule.decode(BlockSchedule.encode(list))
        assertEquals(2, back.size)
        assertEquals("Night focus", back[0].name)
        assertEquals(list[0].copy(name = "Night focus"), back[0])
        assertEquals(list[1], back[1])
    }

    @Test fun badLinesAreSkipped() {
        assertEquals(0, BlockSchedule.decode("garbage\n1\tx\t9999\t0\t1\t\t\t1").size)
        assertEquals(0, BlockSchedule.decode(null).size)
    }

    @Test fun hhmmFormat() = assertEquals("06:05", BlockSchedule.hhmm(t(6, 5)))
}
