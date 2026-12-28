package com.seventeenpi.engine

/**
 * Short-video blocking (YouTube Shorts, Instagram Reels). The person turns each one on; 17π then sends them back
 * when the short-video player is on screen. Normal videos, posts, search and messages keep working.
 *
 * Detection uses only the on-screen view ids that the apps give their short-video player (no text, no pictures,
 * nothing stored or sent). App updates can rename ids, so each surface lists several known ids.
 */
enum class ShortForm(val label: String, val pkg: String, val viewIds: List<String>) {
    YOUTUBE_SHORTS(
        "YouTube Shorts", "com.google.android.youtube",
        listOf("reel_recycler", "reel_player_page_container", "reel_watch_player", "reel_watch_fragment_root"),
    ),
    INSTAGRAM_REELS(
        "Instagram Reels", "com.instagram.android",
        listOf("clips_viewer_view_pager", "clips_viewer_container", "root_clips_layout", "clips_video_container"),
    );

    /** Full resource names as Android reports them ("pkg:id/name"). */
    val fullIds: List<String> get() = viewIds.map { "$pkg:id/$it" }

    companion object {
        val packages: Set<String> = entries.map { it.pkg }.toSet()
        fun forPackage(pkg: String?): ShortForm? = entries.firstOrNull { it.pkg == pkg }
    }
}

/** Decides when to send the person back; [cooldownMs] stops one Short from triggering many backs. */
class ShortFormBlocker(private val cooldownMs: Long = 1_500) {
    private var lastBackAt = Long.MIN_VALUE / 2

    /**
     * [enabled]: the surfaces the person turned on. [visibleIds]: ids found on screen (full or short names).
     * Returns the surface to block now, or null.
     */
    fun check(pkg: String?, visibleIds: Collection<String>, enabled: Set<ShortForm>, now: Long): ShortForm? {
        val form = ShortForm.forPackage(pkg) ?: return null
        if (form !in enabled) return null
        val names = visibleIds.map { it.substringAfter(":id/") }.toSet()
        if (form.viewIds.none { it in names }) return null
        if (now - lastBackAt < cooldownMs) return null
        lastBackAt = now
        return form
    }
}
