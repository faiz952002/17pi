package com.seventeenpi.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTilesTest {
    @Test fun portraitPhoneIsWholePlusTwoByThree() {
        val t = ScreenTiles.of(360, 800)
        assertEquals(7, t.size)
        assertEquals(ScreenTiles.Tile(0, 0, 360, 800), t[0])
        assertEquals(ScreenTiles.Tile(180, 532, 180, 268), t.last())
    }

    @Test fun gridCoversEveryPixelExactlyOnce() {
        for ((w, h) in listOf(360 to 800, 361 to 799, 800 to 360, 1080 to 2400)) {
            val tiles = ScreenTiles.of(w, h).drop(1)
            assertEquals(w.toLong() * h, tiles.sumOf { it.width.toLong() * it.height })
            assertTrue(tiles.all { it.x + it.width <= w && it.y + it.height <= h })
        }
    }

    @Test fun landscapeUsesThreeByTwo() {
        val t = ScreenTiles.of(800, 360)
        assertEquals(7, t.size)
        assertEquals(266, t[1].width)
    }

    @Test fun tinyCaptureIsOnlyWhole() {
        assertEquals(1, ScreenTiles.of(100, 150).size)
    }
}
