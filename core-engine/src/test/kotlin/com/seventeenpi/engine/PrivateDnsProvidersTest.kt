package com.seventeenpi.engine

import com.seventeenpi.engine.dns.PrivateDnsProviders
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class PrivateDnsProvidersTest {
    @Test fun matchesKnownFamilyFiltersIgnoringCaseAndDot() {
        assertEquals(PrivateDnsProviders.ADGUARD_FAMILY, PrivateDnsProviders.match("Family.AdGuard-DNS.com."))
        assertEquals(PrivateDnsProviders.CLOUDFLARE_FAMILY, PrivateDnsProviders.match(" family.cloudflare-dns.com "))
    }

    @Test fun unknownOrUnfilteredIsNotProtection() {
        assertNull(PrivateDnsProviders.match(null))
        assertNull(PrivateDnsProviders.match(""))
        assertNull(PrivateDnsProviders.match("dns.google"))
        assertNull(PrivateDnsProviders.match("dns.adguard-dns.com")) // ads only, no adult filter
        assertNull(PrivateDnsProviders.match("family.adguard-dns.com.evil.example"))
    }
}
