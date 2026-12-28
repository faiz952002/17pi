package com.seventeenpi.engine

/**
 * Domain block list with suffix matching: blocking "example.com" also blocks
 * "www.example.com" and "cdn.example.com", but not "notexample.com".
 * A keyword blocks every website whose name contains it ("casino" blocks "bestcasino.net").
 * An allow-list entry always wins over a block-list entry or keyword.
 */
class DomainMatcher(
    blocked: Collection<String> = emptyList(),
    allowed: Collection<String> = emptyList(),
    keywords: Collection<String> = emptyList(),
) {
    private val keywordList: List<String> = keywords.mapNotNull { normalizeKeyword(it) }.distinct()
    private val blockedSet: Set<String> = blocked.mapNotNullTo(HashSet()) { normalize(it) }
    private val allowedSet: Set<String> = allowed.mapNotNullTo(HashSet()) { normalize(it) }

    val blockedCount: Int get() = blockedSet.size

    fun isBlocked(host: String): Boolean {
        val h = normalize(host) ?: return false
        if (matches(h, allowedSet)) return false
        return matches(h, blockedSet) || keywordList.any { it in h }
    }

    private fun matches(host: String, set: Set<String>): Boolean {
        if (set.isEmpty()) return false
        var candidate = host
        while (true) {
            if (candidate in set) return true
            val dot = candidate.indexOf('.')
            if (dot < 0 || dot == candidate.length - 1) return false
            candidate = candidate.substring(dot + 1)
        }
    }

    companion object {
        /** Keywords: lowercase letters, digits and '-', at least 3 characters (so one letter cannot block everything). */
        fun normalizeKeyword(raw: String): String? =
            raw.trim().lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '-' }.takeIf { it.length >= 3 }

        private val VALID = Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)*$")

        fun normalize(raw: String): String? {
            val h = raw.trim().lowercase().trimEnd('.')
            if (h.isEmpty() || h.length > 253 || !VALID.matches(h)) return null
            return h
        }

        /**
         * Parses hosts-file style or plain lists:
         *   0.0.0.0 example.com
         *   127.0.0.1 example.org  # comment
         *   example.net
         */
        fun parseList(lines: Sequence<String>): List<String> = lines.mapNotNull { line ->
            val content = line.substringBefore('#').trim()
            if (content.isEmpty()) return@mapNotNull null
            val parts = content.split(Regex("\\s+"))
            val isHostsLine = parts[0] == "0.0.0.0" || parts[0] == "127.0.0.1" || parts[0] == "::"
            val host = when {
                isHostsLine && parts.size == 2 -> parts[1]
                !isHostsLine && parts.size == 1 -> parts[0]
                else -> return@mapNotNull null // malformed line
            }
            // Single-label names (localhost, "bad") are never valid block-list entries.
            if ('.' !in host) null else normalize(host)
        }.toList()
    }
}

/**
 * Safe-search enforcement by DNS: queries for a search engine host are answered
 * with the addresses of that engine's documented "safe" hostname.
 */
object SafeSearchRules {
    private val googleSearch = Regex("^(www\\.)?google\\.[a-z]{2,3}(\\.[a-z]{2})?$")

    private val youtubeHosts = setOf(
        "www.youtube.com", "m.youtube.com", "youtube.com",
        "youtubei.googleapis.com", "youtube.googleapis.com", "www.youtube-nocookie.com",
    )

    /**
     * Returns the safe hostname to resolve instead, or null if [host] is not rewritten.
     * [youtube] = false leaves YouTube alone (its Restricted Mode also hides all comments,
     * so users can switch it separately from search engines).
     */
    fun safeTargetFor(host: String, youtube: Boolean = true): String? {
        val h = DomainMatcher.normalize(host) ?: return null
        return when {
            h in youtubeHosts -> if (youtube) "restrict.youtube.com" else null
            googleSearch.matches(h) -> "forcesafesearch.google.com"
            h == "www.bing.com" || h == "bing.com" -> "strict.bing.com"
            h == "duckduckgo.com" || h == "www.duckduckgo.com" -> "safe.duckduckgo.com"
            else -> null
        }
    }
}
