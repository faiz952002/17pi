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
) {
    fun evaluate(query: DnsQuery): DnsVerdict {
        val host = query.name
        if (matcher.isBlocked(host)) return DnsVerdict.Block(host)
        if (safeSearchEnabled) {
            SafeSearchRules.safeTargetFor(host)?.let { return DnsVerdict.SafeSearch(host, it) }
        }
        return DnsVerdict.Forward
    }
}
