package com.seventeenpi.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLimitsTest {
    @Test fun encodeDecodeRoundTripAndBrokenParts() {
        val m = mapOf("com.instagram.android" to 30, "com.google.android.youtube" to 60)
        assertEquals(m, AppLimits.decode(AppLimits.encode(m)))
        assertEquals(mapOf("a.b" to 600, "c.d" to 5), AppLimits.decode("a.b=9999;;bad;x y=3;c.d=1;e.f=abc"))
        assertEquals(emptyMap<String, Int>(), AppLimits.decode(null))
    }

    @Test fun overAndLeft() {
        assertFalse(AppLimits.isOver(29 * 60_000L, 30))
        assertTrue(AppLimits.isOver(30 * 60_000L, 30))
        assertEquals(60_000L, AppLimits.leftMs(29 * 60_000L, 30))
        assertEquals(0L, AppLimits.leftMs(40 * 60_000L, 30))
    }

    @Test fun phoneSettingsAnd17piCannotBeLimited() {
        assertFalse(AppLimits.canLimit("com.android.settings", "com.seventeenpi"))
        assertFalse(AppLimits.canLimit("com.seventeenpi", "com.seventeenpi"))
        assertFalse(AppLimits.canLimit("launcher.x", "com.seventeenpi", "launcher.x"))
        assertTrue(AppLimits.canLimit("com.instagram.android", "com.seventeenpi"))
    }
}
