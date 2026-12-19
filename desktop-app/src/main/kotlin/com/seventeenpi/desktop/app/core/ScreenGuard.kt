package com.seventeenpi.desktop.app.core

import com.seventeenpi.engine.ContentScores
import com.seventeenpi.engine.LiveFrameSmoother
import com.seventeenpi.engine.ProtectionLevel
import com.seventeenpi.engine.ThresholdPolicy
import java.awt.image.BufferedImage

/*
 * Phase 2.4 — Windows Screen Guard, core logic (no UI, no Windows calls, so it is unit-tested).
 *
 * Each screen is captured a few times a second, classified on this PC and the result is smoothed
 * (LiveFrameSmoother) so one odd frame never flashes the shield. Frames are kept in memory only
 * for the moment they are analysed: never written to disk, never sent anywhere.
 */

/** One screen's pixels. Returns null when the screen cannot be captured right now. */
fun interface FrameSource {
    fun grab(): BufferedImage?
}

/** Scores one image (the ONNX model in the app, a fake in tests). */
fun interface FrameScorer {
    fun score(image: BufferedImage): ContentScores
}

/** The protective cover for one screen. */
interface Shield {
    /**
     * True when the shield window is invisible to screen capture (Windows 10 2004+ with
     * WDA_EXCLUDEFROMCAPTURE). Then the guard can keep looking at what is under the shield.
     */
    val excludedFromCapture: Boolean
    val isShowing: Boolean
    fun show(level: ProtectionLevel, frame: BufferedImage)
    fun hide()
}

/** Splits a frame into the whole picture plus a 2×2 grid, so small content on a big screen is not lost when scaled to 224 px. */
object FrameRegions {
    fun of(frame: BufferedImage): List<BufferedImage> {
        val out = ArrayList<BufferedImage>(5)
        out += frame
        val w = frame.width / 2
        val h = frame.height / 2
        if (w >= 64 && h >= 64) {
            for (y in 0..1) for (x in 0..1) out += frame.getSubimage(x * w, y * h, w, h)
        }
        return out
    }
}

/** Per-frame decision: the strictest level over all regions. */
class FrameDecider(private val scorer: FrameScorer, private val policy: () -> ThresholdPolicy) {
    fun decide(frame: BufferedImage): ProtectionLevel {
        val p = policy()
        var level = ProtectionLevel.ALLOW
        for (region in FrameRegions.of(frame)) {
            level = level.stricter(p.decide(scorer.score(region)).level)
            if (level == ProtectionLevel.BLOCK) break
        }
        return level
    }
}

/**
 * The guard for one screen. Call [tick] on a timer.
 *
 * If the shield is invisible to capture, every tick looks under it, so the shield goes away as soon
 * as the content is gone. If it is not (older Windows), the guard cannot see under the shield: it
 * keeps the shield for [holdMs], then hides it for one capture to check again. That brief look is
 * the only moment content can show; it is a documented limitation of the fallback.
 */
class ScreenGuardLoop(
    private val source: FrameSource,
    private val decider: FrameDecider,
    private val shield: Shield,
    private val clock: () -> Long = System::currentTimeMillis,
    private val pause: (Long) -> Unit = { Thread.sleep(it) },
    private val holdMs: Long = 4_000,
    private val repaintMs: Long = 150,
) {
    private val smoother = LiveFrameSmoother()
    private var shownAt = 0L

    var level: ProtectionLevel = ProtectionLevel.ALLOW
        private set
    var framesAnalysed = 0L
        private set
    var framesUnavailable = 0L
        private set
    /** Times the shield appeared (ALLOW → BLUR/BLOCK). */
    var shieldEvents = 0L
        private set

    fun tick(): ProtectionLevel {
        if (shield.isShowing && !shield.excludedFromCapture) {
            if (clock() - shownAt < holdMs) return level
            shield.hide()
            pause(repaintMs)
        }
        val frame = source.grab()
        if (frame == null) {
            framesUnavailable++
            // Cannot see the screen: keep whatever is shown, never relax blindly.
            if (level != ProtectionLevel.ALLOW && !shield.isShowing) showShield(blank(), level)
            return level
        }
        framesAnalysed++
        val previous = level
        level = smoother.push(decider.decide(frame))
        if (level == ProtectionLevel.ALLOW) {
            if (shield.isShowing) shield.hide()
        } else {
            if (previous == ProtectionLevel.ALLOW) shieldEvents++
            // Re-show when the level changed, or when the shield was hidden for a fallback check.
            if (!shield.isShowing || level != previous) showShield(frame, level)
        }
        return level
    }

    fun stop() {
        if (shield.isShowing) shield.hide()
        smoother.reset()
        level = ProtectionLevel.ALLOW
    }

    private fun showShield(frame: BufferedImage, l: ProtectionLevel) {
        shield.show(l, frame)
        shownAt = clock()
    }

    private fun blank() = BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB)
}
