package com.seventeenpi.desktop.app

import com.seventeenpi.desktop.app.core.FrameDecider
import com.seventeenpi.desktop.app.core.FrameRegions
import com.seventeenpi.desktop.app.core.ScreenGuardLoop
import com.seventeenpi.desktop.app.core.Shield
import com.seventeenpi.engine.ContentScores
import com.seventeenpi.engine.ProtectionLevel
import com.seventeenpi.engine.ThresholdPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage

class ScreenGuardTest {

    // Frames are colour-coded so the fake scorer knows what they "contain".
    private val SAFE = Color.WHITE.rgb
    private val EXPLICIT = Color.RED.rgb
    private val SUGGESTIVE = Color.ORANGE.rgb

    private fun frame(fill: Int, w: Int = 400, h: Int = 300, corner: Int? = null): BufferedImage =
        BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).apply {
            for (y in 0 until h) for (x in 0 until w) setRGB(x, y, fill)
            if (corner != null) for (y in h / 2 until h) for (x in w / 2 until w) setRGB(x, y, corner)
        }

    /** Scores by the share of red/orange pixels, like a model that sees what fills the picture. */
    private val scorer = { img: BufferedImage ->
        var red = 0; var orange = 0
        val n = img.width * img.height
        for (y in 0 until img.height) for (x in 0 until img.width) {
            when (img.getRGB(x, y)) { EXPLICIT -> red++; SUGGESTIVE -> orange++ }
        }
        val e = red.toFloat() / n
        val s = orange.toFloat() / n
        ContentScores(explicit = e, suggestive = s, safe = (1f - e - s).coerceAtLeast(0f))
    }
    private val decider = FrameDecider(scorer) { ThresholdPolicy() }

    private class FakeShield(override val excludedFromCapture: Boolean) : Shield {
        override var isShowing = false
        val shown = ArrayList<ProtectionLevel>()
        var hides = 0
        override fun show(level: ProtectionLevel, frame: BufferedImage) { isShowing = true; shown += level }
        override fun hide() { isShowing = false; hides++ }
    }

    private class Feed(var next: BufferedImage?) {
        var grabs = 0
        fun grab(): BufferedImage? { grabs++; return next }
    }

    @Test fun regionsAreWholePlusGrid() {
        assertEquals(5, FrameRegions.of(frame(SAFE)).size)
        assertEquals(1, FrameRegions.of(frame(SAFE, 100, 100)).size) // too small to split
    }

    @Test fun smallExplicitCornerIsCaughtByTheGrid() {
        // Red covers a quarter: the whole picture scores 0.25 (below blur), the corner tile scores 1.0.
        assertEquals(ProtectionLevel.BLOCK, decider.decide(frame(SAFE, corner = EXPLICIT)))
        assertEquals(ProtectionLevel.ALLOW, decider.decide(frame(SAFE)))
        assertEquals(ProtectionLevel.BLUR, decider.decide(frame(SUGGESTIVE)))
    }

    @Test fun oneOddFrameNeverShowsTheShield() {
        val feed = Feed(frame(EXPLICIT)); val shield = FakeShield(true)
        val loop = ScreenGuardLoop(feed::grab, decider, shield)
        loop.tick()
        feed.next = frame(SAFE)
        repeat(5) { loop.tick() }
        assertTrue(shield.shown.isEmpty())
        assertEquals(ProtectionLevel.ALLOW, loop.level)
    }

    @Test fun explicitContentShowsBlockShieldAndCountsOnce() {
        val feed = Feed(frame(EXPLICIT)); val shield = FakeShield(true)
        val loop = ScreenGuardLoop(feed::grab, decider, shield)
        repeat(6) { loop.tick() }
        assertEquals(ProtectionLevel.BLOCK, loop.level)
        assertEquals(listOf(ProtectionLevel.BLOCK), shield.shown) // shown once, not every tick
        assertEquals(1, loop.shieldEvents)
        assertEquals(6, loop.framesAnalysed)
    }

    @Test fun shieldGoesAwayAfterCleanFramesWhenExcludedFromCapture() {
        val feed = Feed(frame(EXPLICIT)); val shield = FakeShield(true)
        val loop = ScreenGuardLoop(feed::grab, decider, shield)
        repeat(3) { loop.tick() }
        assertTrue(shield.isShowing)
        feed.next = frame(SAFE)
        loop.tick(); loop.tick()
        assertTrue("needs 3 clean frames", shield.isShowing)
        loop.tick()
        assertFalse(shield.isShowing)
        assertEquals(ProtectionLevel.ALLOW, loop.level)
    }

    @Test fun suggestiveThenExplicitEscalatesBlurToBlock() {
        val feed = Feed(frame(SUGGESTIVE)); val shield = FakeShield(true)
        val loop = ScreenGuardLoop(feed::grab, decider, shield)
        repeat(2) { loop.tick() }
        assertEquals(ProtectionLevel.BLUR, loop.level)
        feed.next = frame(EXPLICIT)
        repeat(2) { loop.tick() }
        assertEquals(listOf(ProtectionLevel.BLUR, ProtectionLevel.BLOCK), shield.shown)
    }

    @Test fun fallbackHoldsShieldThenLooksUnderIt() {
        var now = 0L
        val feed = Feed(frame(EXPLICIT)); val shield = FakeShield(false)
        val loop = ScreenGuardLoop(feed::grab, decider, shield, clock = { now }, pause = {}, holdMs = 4_000)
        loop.tick(); loop.tick()
        assertTrue(shield.isShowing)
        val grabsWhenShown = feed.grabs
        now += 1_000; loop.tick()
        assertEquals("no capture while the shield covers the screen", grabsWhenShown, feed.grabs)
        now += 4_000; loop.tick()
        assertEquals(grabsWhenShown + 1, feed.grabs)
        assertTrue("still explicit: shield shown again", shield.isShowing)
        assertEquals(1, shield.hides)
    }

    @Test fun unavailableCaptureNeverRelaxes() {
        val feed = Feed(frame(EXPLICIT)); val shield = FakeShield(true)
        val loop = ScreenGuardLoop(feed::grab, decider, shield)
        repeat(3) { loop.tick() }
        feed.next = null
        repeat(5) { loop.tick() }
        assertEquals(ProtectionLevel.BLOCK, loop.level)
        assertTrue(shield.isShowing)
        assertEquals(5, loop.framesUnavailable)
    }

    @Test fun stopHidesShieldAndResets() {
        val feed = Feed(frame(EXPLICIT)); val shield = FakeShield(true)
        val loop = ScreenGuardLoop(feed::grab, decider, shield)
        repeat(3) { loop.tick() }
        loop.stop()
        assertFalse(shield.isShowing)
        assertEquals(ProtectionLevel.ALLOW, loop.level)
    }
}
