package com.seventeenpi.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the bundled seed list: every non-comment line must be a valid domain. Runs from the module directory. */
class SeedListTest {
    private val seed = File("../app/src/main/assets/blocklists/seed.txt")

    @Test fun everySeedLineParses() {
        assertTrue("seed list not found at ${seed.absolutePath}", seed.exists())
        val dataLines = seed.readLines().filter { it.isNotBlank() && !it.trimStart().startsWith("#") }
        val parsed = DomainMatcher.parseList(seed.readLines().asSequence())
        assertEquals(dataLines.size, parsed.size)
        assertEquals("duplicates in seed list", parsed.size, parsed.toSet().size)
    }

    @Test fun seedDoesNotBlockOrdinarySites() {
        val m = DomainMatcher(DomainMatcher.parseList(seed.readLines().asSequence()))
        listOf("wikipedia.org", "google.com", "youtube.com", "khanacademy.org", "who.int", "bbc.co.uk", "quran.com")
            .forEach { assertTrue("$it must not be blocked", !m.isBlocked(it)) }
        assertTrue(m.isBlocked("www.pornhub.com"))
    }
}
