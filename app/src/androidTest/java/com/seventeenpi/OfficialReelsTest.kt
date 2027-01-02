package com.seventeenpi

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.seventeenpi.core.community.OfficialReels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfficialReelsTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun listShipsInTheAppAndIsComplete() {
        val l = OfficialReels.load(ctx, 1)
        assertEquals(100, l.size)
        assertEquals(100, l.map { it.id }.toSet().size)
        assertTrue(l.all { it.url.startsWith("https://github.com/faiz952002/17pi/releases/download/reels-v1/") && it.url.endsWith(".mp4") && it.caption.isNotBlank() })
        assertEquals(25, l.count { it.credit != null })
    }

    @Test fun orderChangesWithTheSeed() = assertNotEquals(OfficialReels.load(ctx, 1).map { it.id }, OfficialReels.load(ctx, 2).map { it.id })

    @Test(expected = IllegalArgumentException::class) fun otherAddressesAreRefused() {
        OfficialReels.parse("""{"base":"https://example.com/","reels":[]}""")
    }
}
