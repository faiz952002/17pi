package com.seventeenpi.engine

import com.seventeenpi.engine.YouTubeStudy.Decision
import org.junit.Assert.assertEquals
import org.junit.Test

class YouTubeStudyTest {
    private val yt = YouTubeStudy.PKG

    @Test fun openingYouTubeDirectlyGoesToStudySearch() {
        val g = YouTubeStudy.Gate()
        assertEquals(Decision.SEND_TO_STUDY, g.onWindow(yt, 1_000, passUntil = 0, ignore = false))
    }

    @Test fun passLetsYouMoveInsideUntilYouLeave() {
        val g = YouTubeStudy.Gate()
        assertEquals(Decision.ALLOW, g.onWindow(yt, 1_000, passUntil = 5_000, ignore = false))
        assertEquals(Decision.ALLOW, g.onWindow(yt, 900_000, passUntil = 5_000, ignore = false))     // a video later
        assertEquals(Decision.ALLOW, g.onWindow("com.android.systemui", 900_100, 5_000, ignore = true))
        assertEquals(Decision.ALLOW, g.onWindow(yt, 900_200, passUntil = 5_000, ignore = false))     // still inside
        assertEquals(Decision.ALLOW, g.onWindow("com.whatsapp", 900_300, 5_000, ignore = false))     // left
        assertEquals(Decision.SEND_TO_STUDY, g.onWindow(yt, 900_400, passUntil = 5_000, ignore = false))
    }

    @Test fun queryIsCleaned() {
        assertEquals("class 10 physics light", YouTubeStudy.query("  class 10\n physics   light "))
        assertEquals("https://www.youtube.com/results?search_query=a+%26+b", YouTubeStudy.searchUrl("a & b"))
    }
}
