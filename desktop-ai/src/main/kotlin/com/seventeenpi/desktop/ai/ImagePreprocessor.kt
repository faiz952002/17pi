package com.seventeenpi.desktop.ai

import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage

enum class Normalization { ZERO_ONE, MINUS_ONE_ONE }

/**
 * Turns any image into the model's NHWC float input (1 × size × size × 3, RGB).
 * Transparent areas are placed on white, matching how they appear to the user.
 * The original image is not modified or kept.
 */
object ImagePreprocessor {

    fun toNhwc(image: BufferedImage, size: Int, norm: Normalization = Normalization.ZERO_ONE): FloatArray {
        require(size > 0)
        val scaled = BufferedImage(size, size, BufferedImage.TYPE_INT_RGB)
        val g = scaled.createGraphics()
        try {
            g.color = Color.WHITE
            g.fillRect(0, 0, size, size)
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.drawImage(image, 0, 0, size, size, null)
        } finally {
            g.dispose()
        }
        val px = scaled.getRGB(0, 0, size, size, null, 0, size)
        val out = FloatArray(size * size * 3)
        var o = 0
        for (p in px) {
            out[o++] = n((p shr 16) and 0xFF, norm)
            out[o++] = n((p shr 8) and 0xFF, norm)
            out[o++] = n(p and 0xFF, norm)
        }
        return out
    }

    private fun n(c: Int, norm: Normalization): Float = when (norm) {
        Normalization.ZERO_ONE -> c / 255f
        Normalization.MINUS_ONE_ONE -> c / 127.5f - 1f
    }
}
