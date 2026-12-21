package com.seventeenpi.engine

/**
 * Splits a captured screen into regions for the image model.
 *
 * The model looks at 224×224 pixels. A whole phone screen squashed to that size makes a single
 * thumbnail in a feed too small to recognise (found on a real phone, Dec 2026). So the guard checks
 * the whole screen plus a grid of tiles and takes the strictest result.
 */
object ScreenTiles {
    data class Tile(val x: Int, val y: Int, val width: Int, val height: Int)

    /** Tiles smaller than this are not worth a model run. */
    const val MIN_EDGE = 64

    /**
     * Whole screen first, then a [cols]×[rows] grid. Portrait screens default to 2×3, landscape to 3×2,
     * so each tile stays close to square (less distortion when scaled to the model's input).
     */
    fun of(width: Int, height: Int, cols: Int = if (height >= width) 2 else 3, rows: Int = if (height >= width) 3 else 2): List<Tile> {
        require(width > 0 && height > 0 && cols > 0 && rows > 0)
        val out = ArrayList<Tile>(1 + cols * rows)
        out += Tile(0, 0, width, height)
        val tw = width / cols
        val th = height / rows
        if (tw < MIN_EDGE || th < MIN_EDGE) return out
        for (r in 0 until rows) for (c in 0 until cols) {
            // The last column/row takes the remainder so the grid covers every pixel.
            val w = if (c == cols - 1) width - c * tw else tw
            val h = if (r == rows - 1) height - r * th else th
            out += Tile(c * tw, r * th, w, h)
        }
        return out
    }
}
