package com.seventeenpi.engine

/**
 * Apps the person chose to block. Some apps can never be blocked, so the phone always stays usable and 17π itself
 * and Android settings stay reachable (the person can always change or turn off any block).
 */
object AppBlockRules {
    val neverBlock: Set<String> = setOf(
        "com.android.settings", "com.android.systemui", "com.android.phone", "com.android.dialer",
        "com.google.android.dialer", "com.samsung.android.dialer", "com.android.emergency", "com.google.android.apps.safetyhub",
        "com.android.packageinstaller", "com.google.android.packageinstaller", "com.android.vending",
    )

    fun canBlock(pkg: String, ownPackage: String, launcher: String? = null): Boolean =
        pkg.isNotBlank() && pkg != ownPackage && pkg != launcher && pkg !in neverBlock && !pkg.startsWith("$ownPackage.")

    /**
     * "Block other browsers": every installed browser except the one the person keeps ([allowed]).
     * Never the person's only browser when none was chosen (then nothing is blocked).
     */
    fun otherBrowsers(browsers: Collection<String>, allowed: String?, ownPackage: String, launcher: String? = null): Set<String> {
        if (allowed.isNullOrBlank() || allowed !in browsers) return emptySet()
        return browsers.filter { it != allowed && canBlock(it, ownPackage, launcher) }.toSet()
    }

    /** True when [pkg] in the foreground should be sent to the home screen. */
    fun isBlocked(pkg: String?, blocked: Set<String>, ownPackage: String, launcher: String? = null): Boolean =
        pkg != null && pkg in blocked && canBlock(pkg, ownPackage, launcher)
}
