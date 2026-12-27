package com.seventeenpi.feature.protection.screen

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.seventeenpi.core.security.PermanentBlur
import com.seventeenpi.engine.ProtectionLevel

/**
 * Full-screen shield drawn over other apps (requires "Display over other apps").
 *
 * Both levels show the screen irreversibly blurred (from a 12 px, for BLOCK an 8 px, copy: no shape can be made out),
 * with a small card; without a frame (rare) the solid green shield is shown. The owner asked for blur (Dec 2026).
 * There is no reveal of the content. Besides leaving, the user can report a mistake: the cover
 * closes and Screen Guard pauses for one minute (only a count of such reports is kept).
 */
class ShieldOverlay(
    private val context: Context,
    private val onDismissed: () -> Unit,
    private val onMistake: () -> Unit = {},
) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private var view: View? = null

    val isShowing: Boolean get() = view != null

    fun show(level: ProtectionLevel, preview: Bitmap?) {
        if (level == ProtectionLevel.ALLOW) return
        hide()
        val root = FrameLayout(context).apply { setBackgroundColor(Color.rgb(15, 77, 48)) }

        if (preview != null) {
            val blurred = PermanentBlur.fromBitmap(preview, tinyEdge = if (level == ProtectionLevel.BLOCK) 8 else 12)
            preview.recycle()
            root.addView(
                ImageView(context).apply {
                    setImageBitmap(blurred)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                },
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
            )
        } else {
            preview?.recycle()
        }

        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(28), dp(28), dp(24))
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(24).toFloat()
            }
        }
        panel.addView(TextView(context).apply {
            text = "17π"
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(31, 122, 77))
            gravity = Gravity.CENTER
        })
        panel.addView(TextView(context).apply {
            text = if (level == ProtectionLevel.BLOCK) "Explicit content blurred" else "Inappropriate content blurred"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(20, 30, 25))
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(6))
        })
        panel.addView(TextView(context).apply {
            text = "Screen Guard covered this screen. Choose something else to look at."
            textSize = 14f
            setTextColor(Color.rgb(90, 100, 95))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(18))
        })
        panel.addView(Button(context).apply {
            text = "Leave this screen"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.rgb(31, 122, 77))
                cornerRadius = dp(14).toFloat()
            }
            setOnClickListener { goHome() }
        })
        panel.addView(Button(context).apply {
            text = "This is a mistake (pause 1 min)"
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.rgb(90, 100, 95))
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { hide(); onMistake() }
        })
        root.addView(
            panel,
            FrameLayout.LayoutParams(dp(300), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.OPAQUE,
        )
        runCatching { wm.addView(root, params) }.onSuccess { view = root }
    }

    private fun goHome() {
        context.startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        hide()
        onDismissed()
    }

    fun hide() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
    }

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()
}
