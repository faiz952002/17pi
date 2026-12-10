package com.seventeenpi.engine

/**
 * Rules that make protection permanent for stored items.
 *
 * - A stored level is never relaxed: re-scanning with a different model or a lower
 *   sensitivity can only keep or raise the level (BLUR stays BLUR, BLOCK stays BLOCK).
 * - A stored value that cannot be read (corruption, unknown future value) fails closed to BLOCK.
 */
object PermanentProtection {

    fun merge(stored: ProtectionLevel?, fresh: ProtectionLevel): ProtectionLevel =
        stored?.stricter(fresh) ?: fresh

    /** null means "no stored record"; an unreadable record becomes BLOCK. */
    fun parseStored(raw: String?): ProtectionLevel? {
        if (raw == null) return null
        return ProtectionLevel.entries.firstOrNull { it.name == raw } ?: ProtectionLevel.BLOCK
    }

    /** Count a statistics event only for a new item or when its level actually rose. */
    fun shouldRecordEvent(stored: ProtectionLevel?, final: ProtectionLevel): Boolean =
        final != ProtectionLevel.ALLOW && stored != final

    /** Whether any pixels of the original may be shown. Only ALLOW shows the original; BLUR shows a derived blur. */
    fun mayShowOriginal(level: ProtectionLevel): Boolean = level == ProtectionLevel.ALLOW

    /** Whether any preview at all (even blurred) may be shown. BLOCK shows nothing. */
    fun mayShowPreview(level: ProtectionLevel): Boolean = level != ProtectionLevel.BLOCK
}
