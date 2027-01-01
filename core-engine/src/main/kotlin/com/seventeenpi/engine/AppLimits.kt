package com.seventeenpi.engine

/**
 * Daily time limits per app ("Instagram 30 minutes a day"). When an app has used its minutes today it goes to the home
 * screen until midnight. Phone, Settings and 17π can never be limited (the same apps [AppBlockRules] never blocks).
 */
object AppLimits {
    val CHOICES = listOf(15, 30, 45, 60, 90, 120)

    fun normalize(min: Int): Int = min.coerceIn(5, 600)

    /** "com.a=30;com.b=60" ↔ map; unknown or broken parts are dropped. */
    fun encode(m: Map<String, Int>): String = m.entries.sortedBy { it.key }.joinToString(";") { "${it.key}=${normalize(it.value)}" }
    fun decode(s: String?): Map<String, Int> = s.orEmpty().split(';').mapNotNull { part ->
        val i = part.indexOf('='); if (i <= 0) return@mapNotNull null
        val pkg = part.substring(0, i).trim(); val min = part.substring(i + 1).trim().toIntOrNull() ?: return@mapNotNull null
        if (!Regex("[A-Za-z0-9_.]+").matches(pkg)) null else pkg to normalize(min)
    }.toMap()

    fun isOver(usedMs: Long, limitMin: Int): Boolean = usedMs >= limitMin * 60_000L

    /** Milliseconds left today before the limit (0 when used up). */
    fun leftMs(usedMs: Long, limitMin: Int): Long = (limitMin * 60_000L - usedMs).coerceAtLeast(0)

    fun canLimit(pkg: String, ownPackage: String, launcher: String? = null): Boolean = AppBlockRules.canBlock(pkg, ownPackage, launcher)
}
