package com.seventeenpi.desktop.ai

import org.junit.Assert.assertEquals
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage

class ImagePreprocessorTest {

    private fun solid(w: Int, h: Int, c: Color, type: Int = BufferedImage.TYPE_INT_RGB) =
        BufferedImage(w, h, type).apply {
            val g = createGraphics(); g.color = c; g.fillRect(0, 0, w, h); g.dispose()
        }

    @Test fun outputHasNhwcLength() {
        assertEquals(224 * 224 * 3, ImagePreprocessor.toNhwc(solid(50, 80, Color.RED), 224).size)
    }

    @Test fun zeroOneNormalisationAndRgbOrder() {
        val v = ImagePreprocessor.toNhwc(solid(10, 10, Color(255, 128, 0)), 4)
        assertEquals(1f, v[0], 1e-6f)
        assertEquals(128 / 255f, v[1], 1e-6f)
        assertEquals(0f, v[2], 1e-6f)
    }

    @Test fun minusOneOneNormalisation() {
        val v = ImagePreprocessor.toNhwc(solid(10, 10, Color.WHITE), 2, Normalization.MINUS_ONE_ONE)
        v.forEach { assertEquals(1f, it, 1e-5f) }
        val b = ImagePreprocessor.toNhwc(solid(10, 10, Color.BLACK), 2, Normalization.MINUS_ONE_ONE)
        b.forEach { assertEquals(-1f, it, 1e-5f) }
    }

    @Test fun transparentPixelsBecomeWhite() {
        val img = BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB) // fully transparent
        ImagePreprocessor.toNhwc(img, 4).forEach { assertEquals(1f, it, 1e-6f) }
    }

    @Test fun largeAndOddShapedImagesAreHandled() {
        assertEquals(224 * 224 * 3, ImagePreprocessor.toNhwc(solid(3000, 200, Color.GRAY), 224).size)
        assertEquals(224 * 224 * 3, ImagePreprocessor.toNhwc(solid(1, 1, Color.GRAY), 224).size)
    }
}
