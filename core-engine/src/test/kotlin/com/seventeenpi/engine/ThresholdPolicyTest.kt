package com.seventeenpi.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ThresholdPolicyTest {
    private val policy = ThresholdPolicy()

    @Test fun normalContentIsAllowed() {
        assertEquals(ProtectionLevel.ALLOW, policy.decide(ContentScores(0.02f, 0.05f, 0.93f)).level)
    }

    @Test fun suggestiveContentIsBlurred() {
        assertEquals(ProtectionLevel.BLUR, policy.decide(ContentScores(0.10f, 0.82f, 0.08f)).level)
    }

    @Test fun explicitContentIsBlocked() {
        assertEquals(ProtectionLevel.BLOCK, policy.decide(ContentScores(0.95f, 0.03f, 0.02f)).level)
    }

    @Test fun mediumExplicitConfidenceIsBlurredNotBlocked() {
        assertEquals(ProtectionLevel.BLUR, policy.decide(ContentScores(0.60f, 0.20f, 0.20f)).level)
    }

    @Test fun lowConfidenceIsAllowed_falsePositiveGuard() {
        // e.g. a medical/educational image with a weak signal stays visible
        assertEquals(ProtectionLevel.ALLOW, policy.decide(ContentScores(0.30f, 0.40f, 0.30f)).level)
    }

    @Test fun boundaryValuesUseInclusiveThresholds() {
        val c = ThresholdConfig()
        assertEquals(ProtectionLevel.BLOCK, policy.decide(ContentScores(c.blockExplicit, 0f, 0f)).level)
        assertEquals(ProtectionLevel.BLUR, policy.decide(ContentScores(c.blurExplicit, 0f, 0f)).level)
    }

    @Test fun customThresholdsAreRespected() {
        val strict = ThresholdPolicy(ThresholdConfig(blockExplicit = 0.5f, blurExplicit = 0.2f, blurSuggestive = 0.3f))
        assertEquals(ProtectionLevel.BLOCK, strict.decide(ContentScores(0.55f, 0f, 0.45f)).level)
        assertEquals(ProtectionLevel.BLUR, strict.decide(ContentScores(0f, 0.35f, 0.65f)).level)
    }

    @Test fun invalidThresholdsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { ThresholdConfig(blockExplicit = 0.4f, blurExplicit = 0.5f) }
        assertThrows(IllegalArgumentException::class.java) { ContentScores(1.2f, 0f, 0f) }
    }

    @Test fun fiveClassMappingCombinesExplicitClasses() {
        val labels = listOf("drawings", "hentai", "neutral", "porn", "sexy")
        val s = ContentScores.fromFiveClass(labels, floatArrayOf(0.05f, 0.30f, 0.05f, 0.55f, 0.05f))
        assertEquals(0.85f, s.explicit, 1e-5f)
        assertEquals(0.05f, s.suggestive, 1e-5f)
        assertEquals(0.10f, s.safe, 1e-5f)
        assertEquals(ProtectionLevel.BLOCK, policy.decide(s).level)
    }

    @Test fun stricterPicksHigherLevel() {
        assertEquals(ProtectionLevel.BLOCK, ProtectionLevel.BLUR.stricter(ProtectionLevel.BLOCK))
        assertEquals(ProtectionLevel.BLUR, ProtectionLevel.BLUR.stricter(ProtectionLevel.ALLOW))
    }

    @Test fun screenNeedsMoreConfidenceToBlurButBlocksTheSame() {
        val std = ThresholdConfig().forScreen()
        assertEquals(0.80f, std.blockExplicit, 1e-6f)
        assertEquals(0.55f, std.blurExplicit, 1e-6f)
        assertEquals(0.85f, std.blurSuggestive, 1e-6f)
        val p = ThresholdPolicy(std)
        assertEquals(ProtectionLevel.ALLOW, p.decide(ContentScores(0.0f, 0.80f, 0.2f)).level) // blurred as a photo, not on screen
        assertEquals(ProtectionLevel.BLUR, p.decide(ContentScores(0.0f, 0.86f, 0.14f)).level)
        assertEquals(ProtectionLevel.ALLOW, p.decide(ContentScores(0.50f, 0.0f, 0.5f)).level)
        assertEquals(ProtectionLevel.BLOCK, p.decide(ContentScores(0.81f, 0.0f, 0.19f)).level)
        // Strict stays valid and stricter than standard on screen.
        val strict = ThresholdConfig(0.65f, 0.30f, 0.55f).forScreen()
        assertTrue(strict.blurExplicit < strict.blockExplicit)
        assertEquals(0.70f, strict.blurSuggestive, 1e-6f)
    }

    @Test fun smootherNeedingThreeOfFourIgnoresTwoFlaggedFrames() {
        val s = LiveFrameSmoother(windowSize = 4, framesToEscalate = 3)
        assertEquals(ProtectionLevel.ALLOW, s.push(ProtectionLevel.BLUR))
        assertEquals(ProtectionLevel.ALLOW, s.push(ProtectionLevel.BLUR))
        assertEquals(ProtectionLevel.ALLOW, s.push(ProtectionLevel.ALLOW))
        assertEquals(ProtectionLevel.BLUR, s.push(ProtectionLevel.BLUR))
    }
}
