package com.seventeenpi.core.security

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

/**
 * Builds an irreversibly blurred preview.
 *
 * The source is first reduced to a tiny grid (default 12 px on the long edge), so the
 * information needed to reconstruct the original no longer exists in memory. It is then
 * smoothed with box-blur passes, washed with white, and scaled up for display.
 * There is no API anywhere in the app that returns an unblurred version.
 */
object PermanentBlur {

    fun fromBitmap(source: Bitmap, tinyEdge: Int = 12, outEdge: Int = 256): Bitmap {
        val ratio = source.width.toFloat() / source.height.coerceAtLeast(1)
        val tw = if (ratio >= 1) tinyEdge else (tinyEdge * ratio).toInt().coerceAtLeast(2)
        val th = if (ratio >= 1) (tinyEdge / ratio).toInt().coerceAtLeast(2) else tinyEdge
        val tiny = Bitmap.createScaledBitmap(source, tw, th, true)
        val blurred = boxBlur(tiny, radius = 1, passes = 3)
        if (blurred !== tiny) tiny.recycle()

        val ow = if (ratio >= 1) outEdge else (outEdge * ratio).toInt().coerceAtLeast(2)
        val oh = if (ratio >= 1) (outEdge / ratio).toInt().coerceAtLeast(2) else outEdge
        val out = Bitmap.createScaledBitmap(blurred, ow, oh, true)
        blurred.recycle()

        // Wash: lowers contrast further so shapes cannot be inferred.
        val mutable = if (out.isMutable) out else out.copy(Bitmap.Config.ARGB_8888, true).also { out.recycle() }
        Canvas(mutable).drawColor(Color.argb(110, 255, 255, 255))
        return mutable
    }

    private fun boxBlur(src: Bitmap, radius: Int, passes: Int): Bitmap {
        val w = src.width
        val h = src.height
        var px = IntArray(w * h).also { src.getPixels(it, 0, w, 0, 0, w, h) }
        repeat(passes) {
            val next = IntArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                var a = 0; var r = 0; var g = 0; var b = 0; var n = 0
                for (dy in -radius..radius) for (dx in -radius..radius) {
                    val xx = (x + dx).coerceIn(0, w - 1)
                    val yy = (y + dy).coerceIn(0, h - 1)
                    val c = px[yy * w + xx]
                    a += c ushr 24; r += (c shr 16) and 0xFF; g += (c shr 8) and 0xFF; b += c and 0xFF; n++
                }
                next[y * w + x] = ((a / n) shl 24) or ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
            }
            px = next
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    /** A neutral placeholder used where even a blurred preview is not allowed (Level 3). */
    fun blockedPlaceholder(edge: Int = 64): Bitmap =
        Bitmap.createBitmap(edge, edge, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).drawPaint(Paint().apply { color = Color.rgb(31, 122, 77) })
        }
}
