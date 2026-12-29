package com.seventeenpi.engine

/**
 * Focus mode: while a Pomodoro round or an SOS block is running, chosen distracting apps go to the home screen.
 * It ends by itself at [untilMs]; phone, Settings and 17π are never blocked (AppBlockRules).
 */
object FocusRules {
    /** Social and short-video apps suggested by default (only those installed matter). */
    val suggested: List<String> = listOf(
        "com.google.android.youtube", "com.instagram.android", "com.facebook.katana", "com.snapchat.android",
        "com.twitter.android", "in.mohalla.sharechat", "in.mohalla.video", "com.eterno.shortvideos", "com.reddit.frontpage",
        "com.zhiliaoapp.musically",
    )

    fun isActive(untilMs: Long, nowMs: Long): Boolean = untilMs > nowMs

    fun isBlocked(pkg: String?, untilMs: Long, nowMs: Long, apps: Set<String>, ownPackage: String, launcher: String? = null): Boolean =
        isActive(untilMs, nowMs) && AppBlockRules.isBlocked(pkg, apps, ownPackage, launcher)

    /** Minutes left, rounded up (0 when off). */
    fun minutesLeft(untilMs: Long, nowMs: Long): Int = if (!isActive(untilMs, nowMs)) 0 else ((untilMs - nowMs + 59_999) / 60_000).toInt()
}
