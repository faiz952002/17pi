package com.seventeenpi

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seventeenpi.core.security.PermanentBlur
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class PermanentBlurTest {

    /** A high-detail checkerboard must lose its detail completely after blurring. */
    @Test fun blurDestroysFineDetail() {
        val src = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        for (y in 0 until 512) for (x in 0 until 512) {
            src.setPixel(x, y, if ((x / 8 + y / 8) % 2 == 0) Color.BLACK else Color.WHITE)
        }
        val out = PermanentBlur.fromBitmap(src)
        var maxNeighbourDiff = 0
        for (y in 0 until out.height) for (x in 1 until out.width) {
            val a = Color.red(out.getPixel(x, y))
            val b = Color.red(out.getPixel(x - 1, y))
            maxNeighbourDiff = maxOf(maxNeighbourDiff, abs(a - b))
        }
        assertTrue("blurred output still has sharp edges: $maxNeighbourDiff", maxNeighbourDiff < 12)
    }

    @Test fun outputIsSmall() {
        val src = Bitmap.createBitmap(4000, 3000, Bitmap.Config.ARGB_8888)
        val out = PermanentBlur.fromBitmap(src)
        assertTrue(out.width <= 256 && out.height <= 256)
    }
}
