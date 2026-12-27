package com.seventeenpi.engine

/**
 * The porn-protection lock (owner's master instructions, Dec 2026): once the person turns it on, with explicit consent,
 * the three porn protections (websites blocked, videos stopped, images blurred) have no ordinary OFF switch in 17π.
 * Everything else stays under the person's control (VPN on or off, other settings).
 *
 * Recovery is open and slow, never secret: "Request unlock" starts a [WAIT_MS] wait; after it the lock can be turned
 * off, and the request can be cancelled at any time. A clock set back does not shorten the wait ([maxSeenAt] is the
 * latest time the app has seen). Android itself always lets the person uninstall the app or stop screen capture; 17π
 * says so and does not hide or block that.
 */
data class ProtectionLock(
    val locked: Boolean = false,
    /** When "Request unlock" was pressed; 0 = no request. */
    val releaseRequestedAt: Long = 0,
) {
    /** The time the wait ends (0: no request). */
    val releaseAt: Long get() = if (releaseRequestedAt == 0L) 0 else releaseRequestedAt + WAIT_MS

    /** Whether the porn protections may be switched off now. */
    fun mayTurnOff(now: Long, maxSeenAt: Long = now): Boolean =
        !locked || (releaseRequestedAt != 0L && maxOf(now, maxSeenAt) >= releaseAt)

    /** Milliseconds left of the wait, or null when no unlock was requested (or not locked). */
    fun waitLeft(now: Long, maxSeenAt: Long = now): Long? =
        if (!locked || releaseRequestedAt == 0L) null else (releaseAt - maxOf(now, maxSeenAt)).coerceAtLeast(0)

    companion object {
        const val WAIT_MS = 24L * 60 * 60 * 1000
    }
}

/**
 * How strongly a flagged part of the screen is hidden (owner's rules): LOW a light blur, MEDIUM a strong blur, HIGH an
 * opaque cover. Explicit content is always at least MEDIUM; clearly explicit (the BLOCK level) is HIGH, and a moving
 * picture there (a video) is also paused.
 */
enum class BlurStrength { LOW, MEDIUM, HIGH;
    companion object {
        fun of(d: ImageDecision): BlurStrength? = when {
            d.level == ProtectionLevel.BLOCK -> HIGH
            d.level == ProtectionLevel.ALLOW -> null
            d.scores.explicit >= d.scores.suggestive -> MEDIUM   // flagged for explicit content: always a strong blur
            else -> LOW                                            // suggestive / revealing only
        }
    }
}
