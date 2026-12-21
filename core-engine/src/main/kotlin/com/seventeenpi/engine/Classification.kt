package com.seventeenpi.engine

/**
 * The three protection levels defined by the 17π product rules.
 *
 * ALLOW  – Level 1, normal content.
 * BLUR   – Level 2, mildly inappropriate content. Permanent blur, never revealable.
 * BLOCK  – Level 3, highly explicit content. Not displayed at all.
 *
 * Ordinal order matters: a higher ordinal is always the stricter outcome.
 */
enum class ProtectionLevel {
    ALLOW, BLUR, BLOCK;

    fun stricter(other: ProtectionLevel): ProtectionLevel = if (other.ordinal > ordinal) other else this
}

/**
 * Model-agnostic scores in [0, 1].
 *
 * explicit   – probability of explicit sexual content / explicit nudity.
 * suggestive – probability of sexualised but non-explicit content.
 * safe       – probability of ordinary content (neutral photos, drawings, etc.).
 *
 * They need not sum to exactly 1 (some models have extra classes), but each must be in range.
 */
data class ContentScores(
    val explicit: Float,
    val suggestive: Float,
    val safe: Float,
) {
    init {
        require(explicit in 0f..1f) { "explicit out of range: $explicit" }
        require(suggestive in 0f..1f) { "suggestive out of range: $suggestive" }
        require(safe in 0f..1f) { "safe out of range: $safe" }
    }

    companion object {
        /**
         * Maps the output of the widely used 5-class NSFW model layout
         * (drawings, hentai, neutral, porn, sexy) to [ContentScores].
         * The order of [labels] must match the model's output tensor.
         */
        fun fromFiveClass(labels: List<String>, probabilities: FloatArray): ContentScores {
            require(labels.size == probabilities.size) { "labels/probabilities size mismatch" }
            fun p(name: String): Float {
                val i = labels.indexOfFirst { it.equals(name, ignoreCase = true) }
                return if (i >= 0) probabilities[i].coerceIn(0f, 1f) else 0f
            }
            val explicit = (p("porn") + p("hentai")).coerceAtMost(1f)
            val suggestive = p("sexy")
            val safe = (p("neutral") + p("drawings")).coerceAtMost(1f)
            return ContentScores(explicit, suggestive, safe)
        }
    }
}

/**
 * Configurable confidence thresholds.
 *
 * - explicit >= [blockExplicit]                       → BLOCK
 * - explicit >= [blurExplicit] or suggestive >= [blurSuggestive] → BLUR
 * - otherwise                                         → ALLOW (low confidence is allowed)
 *
 * Defaults are a conservative starting point. They MUST be calibrated against a
 * properly licensed evaluation set before release (see docs/testing/calibration.md).
 */
data class ThresholdConfig(
    val blockExplicit: Float = 0.80f,
    val blurExplicit: Float = 0.45f,
    val blurSuggestive: Float = 0.70f,
) {
    init {
        require(blockExplicit in 0f..1f && blurExplicit in 0f..1f && blurSuggestive in 0f..1f) {
            "thresholds must be within [0, 1]"
        }
        require(blurExplicit < blockExplicit) { "blurExplicit must be lower than blockExplicit" }
    }

    /**
     * Screen Guard covers whole apps, so a wrong cover hurts more than a wrongly blurred photo.
     * It needs more confidence to blur (explicit +0.10, suggestive +0.15); blocking stays the same.
     * Added after a normal video was covered on a real phone (Dec 2026).
     */
    fun forScreen(): ThresholdConfig = copy(
        blurExplicit = minOf(blurExplicit + 0.10f, blockExplicit - 0.01f),
        blurSuggestive = minOf(blurSuggestive + 0.15f, 0.95f),
    )
}

data class ImageDecision(
    val level: ProtectionLevel,
    val scores: ContentScores,
    val reason: String,
)

class ThresholdPolicy(val config: ThresholdConfig = ThresholdConfig()) {

    fun decide(scores: ContentScores): ImageDecision = when {
        scores.explicit >= config.blockExplicit ->
            ImageDecision(ProtectionLevel.BLOCK, scores, "explicit ≥ ${config.blockExplicit}")
        scores.explicit >= config.blurExplicit ->
            ImageDecision(ProtectionLevel.BLUR, scores, "explicit ≥ ${config.blurExplicit}")
        scores.suggestive >= config.blurSuggestive ->
            ImageDecision(ProtectionLevel.BLUR, scores, "suggestive ≥ ${config.blurSuggestive}")
        else ->
            ImageDecision(ProtectionLevel.ALLOW, scores, "below thresholds")
    }
}
