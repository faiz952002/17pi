package com.seventeenpi.engine.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRulesTest {
    private val sha = "a".repeat(64)
    private fun json(code: Any = 5, url: String = UpdateRules.RELEASE_PREFIX + "v0.3.0/17pi.apk", s: String = sha) =
        """{"versionCode": $code, "versionName": "0.3.0", "apkUrl": "$url", "sha256": "$s", "minSdk": 26, "notes": "Faster \"AI\"\nFixes"}"""

    @Test fun parsesOurManifest() {
        val m = UpdateRules.parse(json())
        assertNotNull(m)
        assertEquals(5, m!!.versionCode)
        assertEquals("0.3.0", m.versionName)
        assertEquals("Faster \"AI\"\nFixes", m.notes)
    }

    @Test fun rejectsOtherHostsAndTricks() {
        assertNull(UpdateRules.parse(json(url = "https://evil.example/17pi.apk")))
        assertNull(UpdateRules.parse(json(url = "http://github.com/faiz952002/17pi/releases/download/v1/17pi.apk")))
        assertNull(UpdateRules.parse(json(url = UpdateRules.RELEASE_PREFIX + "../../other/repo/x.apk")))
        assertNull(UpdateRules.parse(json(url = "https://github.com/faiz952002/17pi/releases/download@evil.example/x.apk")))
        assertNull(UpdateRules.parse(json(url = UpdateRules.RELEASE_PREFIX + "v1/notes.txt")))
    }

    @Test fun rejectsBadHashOrVersion() {
        assertNull(UpdateRules.parse(json(s = "1234")))
        assertNull(UpdateRules.parse(json(code = "\"5\"")))
        assertNull(UpdateRules.parse("not json"))
    }

    @Test fun newerOnlyWhenHigherAndSupported() {
        val m = UpdateRules.parse(json())!!
        assertTrue(UpdateRules.isNewer(m, 4, 35))
        assertFalse(UpdateRules.isNewer(m, 5, 35))
        assertFalse(UpdateRules.isNewer(m, 6, 35))
        assertFalse(UpdateRules.isNewer(m.copy(minSdk = 36), 4, 35))
    }

    @Test fun shaAndSigner() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", UpdateRules.sha256Hex("abc".toByteArray()))
        assertTrue(UpdateRules.sameSigner(setOf("x"), setOf("x")))
        assertFalse(UpdateRules.sameSigner(setOf("x"), setOf("y")))
        assertFalse(UpdateRules.sameSigner(emptySet(), emptySet()))
        assertFalse(UpdateRules.sameSigner(setOf("x"), setOf("x", "y")))
    }
}
