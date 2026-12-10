package com.seventeenpi.desktop.app.core

import java.awt.AlphaComposite
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage

/**
 * Desktop version of the Android PermanentBlur: the image is reduced to a tiny grid first,
 * so the original detail no longer exists, then smoothed, washed with white and scaled up.
 * There is no code path that shows the original of a blurred item.
 */
object DesktopBlur {

    fun permanent(src: BufferedImage, tinyEdge: Int = 12, outEdge: Int = 256): BufferedImage {
        val ratio = src.width.toDouble() / src.height.coerceAtLeast(1)
        val tw = if (ratio >= 1) tinyEdge else (tinyEdge * ratio).toInt().coerceAtLeast(2)
        val th = if (ratio >= 1) (tinyEdge / ratio).toInt().coerceAtLeast(2) else tinyEdge
        val tiny = scale(src, tw, th)
        val smooth = boxBlur(tiny, 3)
        val ow = if (ratio >= 1) outEdge else (outEdge * ratio).toInt().coerceAtLeast(2)
        val oh = if (ratio >= 1) (outEdge / ratio).toInt().coerceAtLeast(2) else outEdge
        val out = scale(smooth, ow, oh)
        val g = out.createGraphics()
        g.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.43f)
        g.color = Color.WHITE
        g.fillRect(0, 0, ow, oh)
        g.dispose()
        return out
    }

    /** A plain green tile for blocked items: nothing of the original is used. */
    fun blockedTile(edge: Int = 256): BufferedImage = BufferedImage(edge, edge, BufferedImage.TYPE_INT_RGB).apply {
        val g = createGraphics(); g.color = Color(15, 77, 48); g.fillRect(0, 0, edge, edge); g.dispose()
    }

    private fun scale(src: BufferedImage, w: Int, h: Int): BufferedImage {
        val out = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics()
        g.color = Color.WHITE
        g.fillRect(0, 0, w, h)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g.drawImage(src, 0, 0, w, h, null)
        g.dispose()
        return out
    }

    private fun boxBlur(img: BufferedImage, passes: Int): BufferedImage {
        val w = img.width; val h = img.height
        var px = img.getRGB(0, 0, w, h, null, 0, w)
        repeat(passes) {
            val next = IntArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                var r = 0; var g = 0; var b = 0; var n = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val c = px[(y + dy).coerceIn(0, h - 1) * w + (x + dx).coerceIn(0, w - 1)]
                    r += (c shr 16) and 0xFF; g += (c shr 8) and 0xFF; b += c and 0xFF; n++
                }
                next[y * w + x] = (0xFF shl 24) or ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
            }
            px = next
        }
        return BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).apply { setRGB(0, 0, w, h, px, 0, w) }
    }
}
