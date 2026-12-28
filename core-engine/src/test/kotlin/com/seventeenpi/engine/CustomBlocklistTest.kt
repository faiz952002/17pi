package com.seventeenpi.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomBlocklistTest {
    @Test fun keywordBlocksMatchingSites() {
        val m = DomainMatcher(keywords = listOf("Casino"))
        assertTrue(m.isBlocked("bestcasino.net"))
        assertTrue(m.isBlocked("www.casino-online.com"))
        assertFalse(m.isBlocked("example.com"))
    }

    @Test fun allowListWinsOverKeyword() {
        val m = DomainMatcher(allowed = listOf("casinoguide.org"), keywords = listOf("casino"))
        assertFalse(m.isBlocked("www.casinoguide.org"))
    }

    @Test fun shortOrEmptyKeywordsAreIgnored() {
        assertNull(DomainMatcher.normalizeKeyword("a"))
        assertNull(DomainMatcher.normalizeKeyword(" .. "))
        assertEquals("bet365", DomainMatcher.normalizeKeyword(" Bet 365 "))
        assertFalse(DomainMatcher(keywords = listOf("e")).isBlocked("example.com"))
    }

    @Test fun chosenAppIsBlocked() {
        assertTrue(AppBlockRules.isBlocked("com.example.game", setOf("com.example.game"), "com.seventeenpi"))
        assertFalse(AppBlockRules.isBlocked("com.example.other", setOf("com.example.game"), "com.seventeenpi"))
        assertFalse(AppBlockRules.isBlocked(null, setOf("com.example.game"), "com.seventeenpi"))
    }

    @Test fun otherBrowsersAreBlockedButNotTheChosenOne() {
        val all = listOf("com.android.chrome", "com.UCMobile.intl", "com.sec.android.app.sbrowser", "com.seventeenpi")
        assertEquals(setOf("com.UCMobile.intl", "com.sec.android.app.sbrowser"), AppBlockRules.otherBrowsers(all, "com.android.chrome", "com.seventeenpi"))
    }

    @Test fun noChosenBrowserBlocksNothing() {
        val all = listOf("com.android.chrome", "com.UCMobile.intl")
        assertTrue(AppBlockRules.otherBrowsers(all, null, "com.seventeenpi").isEmpty())
        assertTrue(AppBlockRules.otherBrowsers(all, "org.uninstalled", "com.seventeenpi").isEmpty())
    }

    @Test fun phoneSettingsLauncherAndSelfAreNeverBlocked() {
        val all = setOf("com.android.settings", "com.google.android.dialer", "com.seventeenpi", "com.seventeenpi.debug", "com.launcher")
        all.forEach { assertFalse(it, AppBlockRules.isBlocked(it, all, "com.seventeenpi", launcher = "com.launcher")) }
    }
}
