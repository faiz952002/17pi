package com.seventeenpi.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockScreenQuotesTest {
    @Test fun ownQuoteWins() = assertEquals("Stay strong", BlockScreenQuotes.forDay(5, "  Stay strong "))
    @Test fun blankUsesBuiltIn() = assertTrue(BlockScreenQuotes.forDay(5, "  ") in BlockScreenQuotes.builtIn)
    @Test fun sameDaySameLine() = assertEquals(BlockScreenQuotes.forDay(40, null), BlockScreenQuotes.forDay(40, null))
    @Test fun anyDayWorks() { (-3..400).forEach { BlockScreenQuotes.forDay(it, null) } }
}
