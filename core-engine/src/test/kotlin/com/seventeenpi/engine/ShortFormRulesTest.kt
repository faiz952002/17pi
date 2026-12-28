package com.seventeenpi.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShortFormRulesTest {
    private val yt = "com.google.android.youtube"
    private val ig = "com.instagram.android"
    private val all = ShortForm.entries.toSet()

    @Test fun shortsPlayerIsBlocked() {
        val b = ShortFormBlocker()
        assertEquals(ShortForm.YOUTUBE_SHORTS, b.check(yt, listOf("$yt:id/reel_recycler"), all, 0))
    }

    @Test fun reelsViewerIsBlocked() {
        val b = ShortFormBlocker()
        assertEquals(ShortForm.INSTAGRAM_REELS, b.check(ig, listOf("$ig:id/clips_viewer_view_pager"), all, 0))
    }

    @Test fun normalVideoOrFeedIsNotBlocked() {
        val b = ShortFormBlocker()
        assertNull(b.check(yt, listOf("$yt:id/watch_player", "$yt:id/results"), all, 0))
        assertNull(b.check(ig, listOf("$ig:id/row_feed_photo_imageview"), all, 0))
    }

    @Test fun onlyTurnedOnSurfacesAreBlocked() {
        val b = ShortFormBlocker()
        assertNull(b.check(yt, listOf("$yt:id/reel_recycler"), setOf(ShortForm.INSTAGRAM_REELS), 0))
    }

    @Test fun otherAppsAreIgnored() {
        val b = ShortFormBlocker()
        assertNull(b.check("com.example.app", listOf("com.example.app:id/reel_recycler"), all, 0))
        assertNull(b.check(null, listOf("reel_recycler"), all, 0))
    }

    @Test fun cooldownStopsRepeatedBacks() {
        val b = ShortFormBlocker(cooldownMs = 1_500)
        val ids = listOf("$yt:id/reel_recycler")
        assertEquals(ShortForm.YOUTUBE_SHORTS, b.check(yt, ids, all, 10_000))
        assertNull(b.check(yt, ids, all, 10_500))
        assertEquals(ShortForm.YOUTUBE_SHORTS, b.check(yt, ids, all, 11_600))
    }
}
