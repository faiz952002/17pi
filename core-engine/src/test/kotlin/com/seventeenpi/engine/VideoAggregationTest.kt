package com.seventeenpi.engine

import com.seventeenpi.engine.ProtectionLevel.ALLOW
import com.seventeenpi.engine.ProtectionLevel.BLOCK
import com.seventeenpi.engine.ProtectionLevel.BLUR
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoAggregationTest {
    private val agg = TemporalAggregator()

    @Test fun cleanVideoIsAllowed() {
        assertEquals(ALLOW, agg.aggregate(List(30) { ALLOW }).level)
    }

    @Test fun emptyVideoIsAllowed() {
        assertEquals(ALLOW, agg.aggregate(emptyList()).level)
    }

    @Test fun singleExplicitFrameDoesNotBlockWholeVideo() {
        val frames = List(30) { if (it == 12) BLOCK else ALLOW }
        assertEquals(BLUR, agg.aggregate(frames).level)
    }

    @Test fun singleSuggestiveFrameIsIgnored() {
        val frames = List(30) { if (it == 5) BLUR else ALLOW }
        assertEquals(ALLOW, agg.aggregate(frames).level)
    }

    @Test fun consecutiveExplicitFramesBlock() {
        val frames = List(30) { if (it in 10..11) BLOCK else ALLOW }
        assertEquals(BLOCK, agg.aggregate(frames).level)
    }

    @Test fun scatteredExplicitFramesAboveRatioBlock() {
        val frames = List(20) { if (it % 5 == 0) BLOCK else ALLOW } // 4/20 = 20%
        assertEquals(BLOCK, agg.aggregate(frames).level)
    }

    @Test fun sustainedSuggestiveSequenceBlurs() {
        val frames = List(30) { if (it in 3..5) BLUR else ALLOW }
        assertEquals(BLUR, agg.aggregate(frames).level)
    }

    @Test fun liveSmootherEscalatesAndRelaxesWithHysteresis() {
        val s = LiveFrameSmoother(windowSize = 4, framesToEscalate = 2, cleanFramesToRelax = 3)
        assertEquals(ALLOW, s.push(BLOCK))      // one frame is not enough
        assertEquals(BLOCK, s.push(BLOCK))      // confirmed
        assertEquals(BLOCK, s.push(ALLOW))      // stays while clean streak is short
        assertEquals(BLOCK, s.push(ALLOW))
        assertEquals(ALLOW, s.push(ALLOW))      // 3 clean frames & window clear of 2 explicit
    }
}
