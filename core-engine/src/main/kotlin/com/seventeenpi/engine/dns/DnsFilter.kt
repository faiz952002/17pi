package com.seventeenpi.engine.dns

import com.seventeenpi.engine.DomainMatcher
import com.seventeenpi.engine.SafeSearchRules

/** What the VPN should do with one DNS query. */
sealed interface DnsVerdict {
    /** Answer locally with a sinkhole address. */
    data class Block(val host: String) : DnsVerdict
    /** Answer with the addresses of a safe-search hostname. */
    data class SafeSearch(val host: String, val target: String) : DnsVerdict
    /** Forward to the upstream resolver unchanged. */
    data object Forward : DnsVerdict
}

class DnsFilter(
    private val matcher: DomainMatcher,
    private val safeSearchEnabled: Boolean,
    /** YouTube Restricted Mode; separate because it also hides all YouTube comments. */
    private val youtubeRestricted: Boolean = safeSearchEnabled,
) {
    fun evaluate(query: DnsQuery): DnsVerdict {
        val host = query.name
        if (matcher.isBlocked(host)) return DnsVerdict.Block(host)
        val target = SafeSearchRules.safeTargetFor(host, youtube = youtubeRestricted)
        if (target != null) {
            val isYouTube = target == "restrict.youtube.com"
            if (if (isYouTube) youtubeRestricted else safeSearchEnabled) return DnsVerdict.SafeSearch(host, target)
        }
        return DnsVerdict.Forward
    }
}
