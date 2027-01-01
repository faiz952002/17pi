package com.seventeenpi.engine

/**
 * 5. YouTube study mode: YouTube opens only through 17π's study search (search → results → videos).
 * Opening YouTube any other way (launcher, a link, the home feed app) sends the person to the study search.
 * Shorts stay blocked while it is on. One entry lets the person move around inside YouTube until they leave it.
 */
object YouTubeStudy {
    const val PKG = "com.google.android.youtube"
    /** How long after "Search on YouTube" the YouTube window may appear. */
    const val PASS_MS = 60_000L
    val SUBJECTS = listOf("Maths", "Physics", "Chemistry", "Biology", "English", "History", "Coding", "Quran", "UPSC", "NEET")

    enum class Decision { ALLOW, SEND_TO_STUDY }

    /** Keeps "inside YouTube through study search" across window changes. */
    class Gate {
        var inside = false
            private set

        /** [ignore]: windows that are not a real app switch (system UI, keyboard). */
        fun onWindow(pkg: String, now: Long, passUntil: Long, ignore: Boolean): Decision {
            if (ignore) return Decision.ALLOW
            if (pkg != PKG) { inside = false; return Decision.ALLOW }
            if (inside) return Decision.ALLOW
            if (now <= passUntil) { inside = true; return Decision.ALLOW }
            return Decision.SEND_TO_STUDY
        }
    }

    /** The query sent to YouTube: trimmed, one line, at most 100 characters. */
    fun query(text: String): String = text.replace(Regex("\\s+"), " ").trim().take(100)

    fun searchUrl(q: String): String = "https://www.youtube.com/results?search_query=" + java.net.URLEncoder.encode(query(q), "UTF-8")
}
