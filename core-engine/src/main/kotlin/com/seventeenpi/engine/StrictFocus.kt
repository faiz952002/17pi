package com.seventeenpi.engine

/**
 * 3. Strict focus session: a subject tag, a length, and "only allowed apps" until it ends.
 * In strict mode it can be stopped early only by typing [STOP_PHRASE] (a pause to think, not a lock:
 * phone, Settings and 17π always open, so the person can always turn the blocker off).
 */
object StrictFocus {
    val SUBJECTS = listOf("Study", "Work", "Reading", "Coding", "Exam prep", "Writing")
    val LENGTHS = listOf(25, 45, 60, 90, 120)
    const val STOP_PHRASE = "I choose to stop"
    const val PREFIX = "Strict focus · "
    private val allowHints = listOf("calculator", "deskclock", ".clock", "camera", "contacts", "messaging", "mms", "dictionary")

    fun clean(subject: String): String = subject.replace("·", " ").trim().replace(Regex("\\s+"), " ").take(30).ifBlank { "Focus" }

    /** Calculator, clock, camera, contacts and messages stay open by default (OTP codes, alarms). */
    fun suggestedAllowed(pkgs: Collection<String>): Set<String> = pkgs.filter { p -> allowHints.any { p.contains(it) } }.toSet()

    /** Every launchable app except the allowed ones and those that are never blocked. */
    fun blockSet(launchable: Collection<String>, allowed: Set<String>, ownPackage: String, launcher: String? = null): Set<String> =
        launchable.filter { it !in allowed && AppBlockRules.canBlock(it, ownPackage, launcher) }.toSet()

    fun label(subject: String, early: Boolean): String = PREFIX + clean(subject) + if (early) " · ended early" else ""

    fun subjectOf(label: String): String? = if (label.startsWith(PREFIX)) label.removePrefix(PREFIX).substringBefore(" · ").ifBlank { null } else null

    /** (label, minutes) → minutes per subject, largest first; non-strict entries are left out. */
    fun bySubject(items: List<Pair<String, Int>>): List<Pair<String, Int>> =
        items.mapNotNull { (l, m) -> subjectOf(l)?.let { it to m } }.groupBy({ it.first }, { it.second })
            .map { (s, ms) -> s to ms.sum() }.filter { it.second > 0 }.sortedByDescending { it.second }

    fun canStop(strict: Boolean, typed: String): Boolean = !strict || typed.trim().equals(STOP_PHRASE, ignoreCase = true)

    fun minutesDone(startedMs: Long, untilMs: Long, nowMs: Long): Int =
        if (startedMs <= 0) 0 else ((minOf(nowMs, untilMs) - startedMs) / 60_000).toInt().coerceAtLeast(0)
}
