package com.seventeenpi.feature.protection.screen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import com.seventeenpi.core.security.PermanentBlur
import com.seventeenpi.engine.BlurStrength

/**
 * Blurs only the parts of the screen where Screen Guard found something (the owner's request, Dec 2026): one small
 * window per part, showing that part of the screen irreversibly blurred, with no message. The rest of the screen works
 * as usual (scroll by touching outside the blur). A blur window keeps the touches on itself: Android 12+ lets touches
 * pass through another app's window only when it is at most 80% opaque, and then the picture would show through.
 * The windows are FLAG_SECURE, so Screen Guard's own capture sees them as black and does not analyse its own blur.
 * Needs "Display over other apps".
 */
class RegionBlur(private val context: Context) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private val views = mutableListOf<View>()

    val isShowing: Boolean get() = views.isNotEmpty()

    /**
     * [parts] are in the coordinates of [frame] (the low-resolution capture of the whole screen), each with its strength:
     * LOW a light blur, MEDIUM a strong blur, HIGH an opaque cover (only the average colours are left).
     */
    fun show(parts: List<Pair<Rect, BlurStrength>>, frame: Bitmap) {
        hide()
        val real = DisplayMetrics()
        @Suppress("DEPRECATION")
        context.getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(real)
        val sx = real.widthPixels.toFloat() / frame.width
        val sy = real.heightPixels.toFloat() / frame.height
        for ((r, strength) in parts) {
            val c = Rect(r); if (!c.intersect(0, 0, frame.width, frame.height) || c.width() < 4 || c.height() < 4) continue
            val crop = Bitmap.createBitmap(frame, c.left, c.top, c.width(), c.height())
            val edge = when (strength) { BlurStrength.LOW -> 16; BlurStrength.MEDIUM -> 7; BlurStrength.HIGH -> 2 }
            val blurred = try { PermanentBlur.fromBitmap(crop, tinyEdge = edge) } finally { crop.recycle() }
            val v = ImageView(context).apply { setImageBitmap(blurred); scaleType = ImageView.ScaleType.FIT_XY }
            val p = WindowManager.LayoutParams(
                (c.width() * sx).toInt() + 2, (c.height() * sy).toInt() + 2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_SECURE,
                PixelFormat.OPAQUE,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (c.left * sx).toInt() - 1; y = (c.top * sy).toInt() - 1
                if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                title = "17pi-blur"
            }
            runCatching { wm.addView(v, p) }.onSuccess { views += v }
        }
    }

    fun hide() {
        for (v in views) runCatching { wm.removeView(v) }
        views.clear()
    }
}
