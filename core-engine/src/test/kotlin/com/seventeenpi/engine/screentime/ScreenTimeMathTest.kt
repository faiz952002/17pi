package com.seventeenpi.engine.screentime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenTimeMathTest {
    private val m = 60_000L
    private fun s(p: String, t: Long) = UsageEvent(p, t * m, true)
    private fun e(p: String, t: Long) = UsageEvent(p, t * m, false)

    @Test fun startStopPairsAddUp() {
        val r = ScreenTimeMath.perApp(listOf(s("ig", 10), e("ig", 40), s("yt", 50), e("yt", 60), s("ig", 70), e("ig", 75)), 0, 1440 * m)
        assertEquals(listOf(AppTime("ig", 35 * m), AppTime("yt", 10 * m)), r)
        assertEquals(45 * m, ScreenTimeMath.total(r))
    }

    @Test fun aNewAppEndsThePreviousOne() {
        val r = ScreenTimeMath.perApp(listOf(s("a", 0), s("b", 20), e("b", 30)), 0, 100 * m)
        assertEquals(listOf(AppTime("a", 20 * m), AppTime("b", 10 * m)), r)
    }

    @Test fun openAtTheEdgesIsClippedToThePeriodAndNow() {
        // in front since before the day began (first event is its stop), and still in front now
        val r = ScreenTimeMath.perApp(listOf(e("a", 105), s("b", 110)), 100 * m, 200 * m, now = 130 * m)
        assertEquals(listOf(AppTime("b", 20 * m), AppTime("a", 5 * m)), r)
        assertEquals(emptyList<AppTime>(), ScreenTimeMath.perApp(listOf(s("a", 10)), 100 * m, 200 * m, now = 50 * m))
    }

    @Test fun ignoredAppsAndBlipsAreLeftOut() {
        val r = ScreenTimeMath.perApp(listOf(s("launcher", 0), s("a", 10), UsageEvent("x", 20 * m, true), UsageEvent("x", 20 * m + 500, false), e("a", 30)), 0, 100 * m, ignore = setOf("launcher"))
        assertEquals(listOf("a"), r.map { it.pkg })
    }

    @Test fun changeAndLabel() {
        assertEquals(-25, ScreenTimeMath.change(90 * m, 120 * m))
        assertEquals(50, ScreenTimeMath.change(90 * m, 60 * m))
        assertNull(ScreenTimeMath.change(10 * m, 0))
        assertEquals("under 1m", ScreenTimeMath.label(30_000))
        assertEquals("45m", ScreenTimeMath.label(45 * m))
        assertEquals("2h 05m", ScreenTimeMath.label(125 * m))
    }
}
