package com.seventeenpi.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusRulesTest {
    private val yt = "com.google.android.youtube"
    @Test fun blocksOnlyWhileActive() {
        assertTrue(FocusRules.isBlocked(yt, 10_000, 5_000, setOf(yt), "com.seventeenpi"))
        assertFalse(FocusRules.isBlocked(yt, 10_000, 10_000, setOf(yt), "com.seventeenpi"))
        assertFalse(FocusRules.isBlocked("com.other", 10_000, 5_000, setOf(yt), "com.seventeenpi"))
    }
    @Test fun neverBlocksSettingsOrSelf() {
        assertFalse(FocusRules.isBlocked("com.android.settings", 10_000, 5_000, setOf("com.android.settings"), "com.seventeenpi"))
        assertFalse(FocusRules.isBlocked("com.seventeenpi", 10_000, 5_000, setOf("com.seventeenpi"), "com.seventeenpi"))
    }
    @Test fun minutesLeftRoundsUp() {
        assertEquals(0, FocusRules.minutesLeft(1_000, 2_000))
        assertEquals(1, FocusRules.minutesLeft(61_000, 2_000))
        assertEquals(25, FocusRules.minutesLeft(25 * 60_000L, 0))
    }
}
