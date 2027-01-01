package com.seventeenpi.engine

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class FocusNoiseTest {
    private fun rms(a: ShortArray) = kotlin.math.sqrt(a.map { it.toDouble() * it }.average())
    private fun diffRms(a: ShortArray) = kotlin.math.sqrt((1 until a.size).map { val d = (a[it] - a[it - 1]).toDouble(); d * d }.average())

    @Test fun everySoundMakesSoundInRange() {
        FocusNoise.Kind.entries.forEach { k ->
            val buf = ShortArray(44_100); FocusNoise(k).fill(buf)
            assertTrue("$k silent", rms(buf) > 300)
            assertTrue("$k clips", buf.all { abs(it.toInt()) < 32767 })
        }
    }

    @Test fun brownIsDeeperThanWhite() {
        val w = ShortArray(22_050).also { FocusNoise(FocusNoise.Kind.WHITE).fill(it) }
        val b = ShortArray(22_050).also { FocusNoise(FocusNoise.Kind.BROWN).fill(it) }
        assertTrue(diffRms(b) / rms(b) < diffRms(w) / rms(w) / 5)
    }

    @Test fun volumeZeroIsSilent() {
        val buf = ShortArray(1000); FocusNoise(FocusNoise.Kind.RAIN).fill(buf, 0.0)
        assertTrue(buf.all { it.toInt() == 0 })
    }
}
