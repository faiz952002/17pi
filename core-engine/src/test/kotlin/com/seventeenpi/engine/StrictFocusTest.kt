package com.seventeenpi.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrictFocusTest {
    @Test fun labelsRoundTrip() {
        assertEquals("Strict focus · Exam prep", StrictFocus.label("  Exam   prep ", false))
        assertEquals("Maths", StrictFocus.subjectOf(StrictFocus.label("Maths", true)))
        assertEquals("Focus", StrictFocus.clean(" · "))
        assertNull(StrictFocus.subjectOf("Pomodoro · 2 distractions"))
    }

    @Test fun sumsBySubject() {
        val r = StrictFocus.bySubject(listOf("Strict focus · Study" to 25, "Pomodoro" to 50, "Strict focus · Work · ended early" to 10, "Strict focus · Study" to 45))
        assertEquals(listOf("Study" to 70, "Work" to 10), r)
    }

    @Test fun blocksAllButAllowedAndSafeApps() {
        val all = listOf("com.instagram.android", "com.android.settings", "com.google.android.calculator", "com.seventeenpi", "com.android.dialer", "home")
        val allowed = StrictFocus.suggestedAllowed(all)
        assertEquals(setOf("com.google.android.calculator"), allowed)
        assertEquals(setOf("com.instagram.android"), StrictFocus.blockSet(all, allowed, "com.seventeenpi", "home"))
    }

    @Test fun stopNeedsPhraseOnlyWhenStrict() {
        assertTrue(StrictFocus.canStop(false, ""))
        assertFalse(StrictFocus.canStop(true, "stop"))
        assertTrue(StrictFocus.canStop(true, " i choose to stop "))
        assertEquals(30, StrictFocus.minutesDone(0L + 1, 1 + 30 * 60_000L, 1 + 99 * 60_000L))
        assertEquals(0, StrictFocus.minutesDone(0, 10, 20))
    }
}
