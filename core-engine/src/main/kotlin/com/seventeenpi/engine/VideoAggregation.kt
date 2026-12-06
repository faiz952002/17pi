package com.seventeenpi.engine

/**
 * Rules for turning per-frame decisions into one decision for a whole video.
 *
 * A single frame is never enough to BLOCK a video: misclassifying one frame of a
 * documentary or a sports broadcast must not block it. Blocking needs either a run
 * of consecutive explicit frames or a meaningful share of explicit frames.
 */
data class VideoAggregationConfig(
    val minConsecutiveExplicitToBlock: Int = 2,
    val explicitRatioToBlock: Float = 0.15f,
    val minExplicitFramesForRatio: Int = 2,
    val minConsecutiveFlaggedToBlur: Int = 2,
    val flaggedRatioToBlur: Float = 0.20f,
) {
    init {
        require(minConsecutiveExplicitToBlock >= 1)
        require(minConsecutiveFlaggedToBlur >= 1)
        require(minExplicitFramesForRatio >= 1)
        require(explicitRatioToBlock in 0f..1f && flaggedRatioToBlur in 0f..1f)
    }
}

data class VideoDecision(
    val level: ProtectionLevel,
    val framesAnalysed: Int,
    val explicitFrames: Int,
    val flaggedFrames: Int,
    val reason: String,
)

class TemporalAggregator(private val config: VideoAggregationConfig = VideoAggregationConfig()) {

    /** [frames] must be in playback order. */
    fun aggregate(frames: List<ProtectionLevel>): VideoDecision {
        if (frames.isEmpty()) {
            return VideoDecision(ProtectionLevel.ALLOW, 0, 0, 0, "no frames analysed")
        }
        val explicit = frames.count { it == ProtectionLevel.BLOCK }
        val flagged = frames.count { it != ProtectionLevel.ALLOW }
        val longestExplicitRun = longestRun(frames) { it == ProtectionLevel.BLOCK }
        val longestFlaggedRun = longestRun(frames) { it != ProtectionLevel.ALLOW }
        val n = frames.size.toFloat()

        val level = when {
            longestExplicitRun >= config.minConsecutiveExplicitToBlock -> ProtectionLevel.BLOCK
            explicit >= config.minExplicitFramesForRatio && explicit / n >= config.explicitRatioToBlock -> ProtectionLevel.BLOCK
            // A lone explicit frame is not proof of an explicit video, but it is not ignored either.
            explicit >= 1 -> ProtectionLevel.BLUR
            longestFlaggedRun >= config.minConsecutiveFlaggedToBlur -> ProtectionLevel.BLUR
            flagged / n >= config.flaggedRatioToBlur -> ProtectionLevel.BLUR
            else -> ProtectionLevel.ALLOW
        }
        val reason = "frames=${frames.size} explicit=$explicit flagged=$flagged " +
            "runExplicit=$longestExplicitRun runFlagged=$longestFlaggedRun"
        return VideoDecision(level, frames.size, explicit, flagged, reason)
    }

    private inline fun longestRun(frames: List<ProtectionLevel>, match: (ProtectionLevel) -> Boolean): Int {
        var best = 0
        var current = 0
        for (f in frames) {
            current = if (match(f)) current + 1 else 0
            if (current > best) best = current
        }
        return best
    }
}

/**
 * Sliding-window smoother for live frames (screen analysis). Escalates quickly
 * when explicit content is confirmed, and relaxes only after a run of clean frames
 * so the protective overlay does not flicker.
 */
class LiveFrameSmoother(
    private val windowSize: Int = 4,
    private val framesToEscalate: Int = 2,
    private val cleanFramesToRelax: Int = 3,
) {
    init {
        require(windowSize >= framesToEscalate && framesToEscalate >= 1 && cleanFramesToRelax >= 1)
    }

    private val window = ArrayDeque<ProtectionLevel>()
    private var cleanStreak = 0
    var current: ProtectionLevel = ProtectionLevel.ALLOW
        private set

    fun push(frame: ProtectionLevel): ProtectionLevel {
        window.addLast(frame)
        if (window.size > windowSize) window.removeFirst()
        cleanStreak = if (frame == ProtectionLevel.ALLOW) cleanStreak + 1 else 0

        val explicitInWindow = window.count { it == ProtectionLevel.BLOCK }
        val flaggedInWindow = window.count { it != ProtectionLevel.ALLOW }
        val target = when {
            explicitInWindow >= framesToEscalate -> ProtectionLevel.BLOCK
            flaggedInWindow >= framesToEscalate -> ProtectionLevel.BLUR
            else -> ProtectionLevel.ALLOW
        }
        current = when {
            target.ordinal > current.ordinal -> target
            cleanStreak >= cleanFramesToRelax -> target
            else -> current
        }
        return current
    }

    fun reset() {
        window.clear()
        cleanStreak = 0
        current = ProtectionLevel.ALLOW
    }
}
