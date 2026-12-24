package com.seventeenpi.engine.dns

/**
 * Android "Private DNS" (DNS-over-TLS) family filters that 17π can suggest instead of its local VPN.
 * With Private DNS there is no VPN icon, but the filtering is done by the provider, not by 17π:
 * 17π's own block/allow lists and switches do not apply.
 */
data class PrivateDnsProvider(
    val id: String,
    val name: String,
    val hostname: String,
    val blocksAdult: Boolean,
    val enforcesSafeSearch: Boolean,
    val enforcesYouTubeRestricted: Boolean,
    val note: String,
)

object PrivateDnsProviders {
    val ADGUARD_FAMILY = PrivateDnsProvider(
        id = "adguard_family", name = "AdGuard DNS — Family protection", hostname = "family.adguard-dns.com",
        blocksAdult = true, enforcesSafeSearch = true, enforcesYouTubeRestricted = true,
        note = "Blocks adult sites, ads and trackers, and turns on Safe Search and YouTube Safe Mode.",
    )
    val CLOUDFLARE_FAMILY = PrivateDnsProvider(
        id = "cloudflare_family", name = "Cloudflare — Family", hostname = "family.cloudflare-dns.com",
        blocksAdult = true, enforcesSafeSearch = false, enforcesYouTubeRestricted = false,
        note = "Blocks adult and malware sites. Does not force Safe Search or YouTube Restricted Mode.",
    )
    val ALL = listOf(ADGUARD_FAMILY, CLOUDFLARE_FAMILY)

    /** The known family filter for an Android Private DNS hostname, or null (off, automatic or unknown). */
    fun match(hostname: String?): PrivateDnsProvider? {
        val h = hostname?.trim()?.trimEnd('.')?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        return ALL.firstOrNull { it.hostname == h }
    }
}
