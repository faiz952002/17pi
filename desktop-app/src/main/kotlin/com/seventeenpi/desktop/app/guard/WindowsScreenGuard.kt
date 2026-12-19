package com.seventeenpi.desktop.app.guard

import com.seventeenpi.desktop.app.core.DesktopBlur
import com.seventeenpi.desktop.app.core.FrameDecider
import com.seventeenpi.desktop.app.core.FrameSource
import com.seventeenpi.desktop.app.core.ScreenGuardLoop
import com.seventeenpi.desktop.app.core.Shield
import com.seventeenpi.engine.ProtectionLevel
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.win32.StdCallLibrary
import java.awt.Color
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.GraphicsDevice
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.Robot
import java.awt.Toolkit
import java.awt.Window
import java.awt.image.BufferedImage
import javax.swing.JPanel
import javax.swing.JWindow
import javax.swing.SwingUtilities

/*
 * Phase 2.4 — the Windows parts of Screen Guard: screen capture, the shield window and the
 * background loop. Uses only standard Windows APIs; no driver, no admin rights, no hooks.
 */

/** The few user32 calls the shield needs. */
@Suppress("FunctionName")
internal interface User32Guard : StdCallLibrary {
    fun GetWindowLongW(hWnd: Pointer, nIndex: Int): Int
    fun SetWindowLongW(hWnd: Pointer, nIndex: Int, dwNewLong: Int): Int
    fun SetWindowDisplayAffinity(hWnd: Pointer, dwAffinity: Int): Boolean
    fun SetLayeredWindowAttributes(hWnd: Pointer, crKey: Int, bAlpha: Byte, dwFlags: Int): Boolean

    companion object {
        const val GWL_EXSTYLE = -20
        const val WS_EX_TRANSPARENT = 0x00000020 // mouse clicks pass through
        const val WS_EX_TOOLWINDOW = 0x00000080 // not in Alt+Tab or the taskbar
        const val WS_EX_LAYERED = 0x00080000
        const val WS_EX_NOACTIVATE = 0x08000000 // never takes keyboard focus
        const val WDA_EXCLUDEFROMCAPTURE = 0x00000011 // Windows 10 2004+
        const val LWA_ALPHA = 0x00000002

        val instance: User32Guard? by lazy {
            runCatching { Native.load("user32", User32Guard::class.java) }.getOrNull()
        }
    }
}

/** Captures one monitor with java.awt.Robot (GDI). Protected (DRM) video shows black and is not analysed. */
class RobotFrameSource(private val device: GraphicsDevice) : FrameSource {
    private val robot = Robot(device)
    override fun grab(): BufferedImage? = runCatching {
        robot.createScreenCapture(device.defaultConfiguration.bounds)
    }.getOrNull()
}

/**
 * A topmost window over one monitor's work area (the taskbar stays reachable). Clicks pass through
 * it, it never takes focus, and on Windows 10 2004+ it is left out of screen capture so the guard
 * can keep checking what is underneath.
 */
class WindowsShield(private val area: Rectangle) : Shield {
    @Volatile override var excludedFromCapture = false
        private set
    @Volatile var clickThrough = false
        private set
    @Volatile override var isShowing = false
        private set

    @Volatile private var level = ProtectionLevel.ALLOW
    @Volatile private var cover: BufferedImage? = null
    private lateinit var window: JWindow

    init {
        onEdt {
            window = JWindow().apply {
                type = Window.Type.UTILITY
                isAlwaysOnTop = true
                focusableWindowState = false
                bounds = area
                contentPane = Painter()
                addNotify() // creates the native window so its style can be set before it is shown
            }
            styleNativeWindow()
        }
    }

    override fun show(level: ProtectionLevel, frame: BufferedImage) {
        this.level = level
        cover = if (level == ProtectionLevel.BLUR) DesktopBlur.permanent(frame, outEdge = 320) else null
        isShowing = true
        onEdt {
            if (!window.isVisible) {
                window.isVisible = true
                if (!excludedFromCapture || !clickThrough) styleNativeWindow() // some styles only stick once shown
            }
            window.toFront()
            window.repaint()
        }
    }

    override fun hide() {
        isShowing = false
        onEdt { window.isVisible = false }
    }

    fun dispose() {
        isShowing = false
        onEdt { window.dispose() }
    }

    private fun styleNativeWindow() {
        val u = User32Guard.instance ?: return
        val hwnd = runCatching { Native.getWindowPointer(window) }.getOrNull() ?: return
        runCatching {
            val ex = u.GetWindowLongW(hwnd, User32Guard.GWL_EXSTYLE)
            val want = ex or User32Guard.WS_EX_TRANSPARENT or User32Guard.WS_EX_LAYERED or
                User32Guard.WS_EX_TOOLWINDOW or User32Guard.WS_EX_NOACTIVATE
            u.SetWindowLongW(hwnd, User32Guard.GWL_EXSTYLE, want)
            // A layered window is invisible until its alpha is set: keep it fully opaque.
            u.SetLayeredWindowAttributes(hwnd, 0, 255.toByte(), User32Guard.LWA_ALPHA)
            clickThrough = (u.GetWindowLongW(hwnd, User32Guard.GWL_EXSTYLE) and User32Guard.WS_EX_TRANSPARENT) != 0
        }
        if (!excludedFromCapture) {
            excludedFromCapture = runCatching { u.SetWindowDisplayAffinity(hwnd, User32Guard.WDA_EXCLUDEFROMCAPTURE) }.getOrDefault(false)
        }
    }

    private inner class Painter : JPanel() {
        init { isOpaque = true; background = Color(0xF1, 0xF8, 0xF4) }

        override fun paintComponent(g0: Graphics) {
            val g = g0 as Graphics2D
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            val blurred = cover
            if (level == ProtectionLevel.BLUR && blurred != null) {
                g.drawImage(blurred, 0, 0, width, height, null)
                g.color = Color(255, 255, 255, 120)
                g.fillRect(0, 0, width, height)
            } else {
                g.color = background
                g.fillRect(0, 0, width, height)
            }
            val title = if (level == ProtectionLevel.BLOCK) "Blocked by 17π" else "Blurred by 17π"
            val sub = if (level == ProtectionLevel.BLOCK) "Explicit content was detected on this screen."
            else "Inappropriate content was detected on this screen."
            g.color = Color(0x1B, 0x7F, 0x4C)
            g.font = Font(Font.SANS_SERIF, Font.BOLD, 34)
            centre(g, title, height / 2 - 10)
            g.color = Color(0x45, 0x55, 0x4C)
            g.font = Font(Font.SANS_SERIF, Font.PLAIN, 17)
            centre(g, sub, height / 2 + 26)
            centre(g, "The cover goes away when the content is gone. Scroll or close it underneath.", height / 2 + 52)
        }

        private fun centre(g: Graphics2D, s: String, y: Int) {
            val w = g.fontMetrics.stringWidth(s)
            g.drawString(s, (width - w) / 2, y)
        }
    }

    companion object {
        fun onEdt(block: () -> Unit) {
            if (SwingUtilities.isEventDispatchThread()) block() else SwingUtilities.invokeAndWait(block)
        }

        /** The monitor's area minus the taskbar. */
        fun workArea(device: GraphicsDevice): Rectangle {
            val cfg = device.defaultConfiguration
            val b = cfg.bounds
            val i = Toolkit.getDefaultToolkit().getScreenInsets(cfg)
            return Rectangle(b.x + i.left, b.y + i.top, b.width - i.left - i.right, b.height - i.top - i.bottom)
        }
    }
}

data class GuardStatus(
    val running: Boolean = false,
    val screens: Int = 0,
    val level: ProtectionLevel = ProtectionLevel.ALLOW,
    val framesAnalysed: Long = 0,
    val framesUnavailable: Long = 0,
    val shieldEvents: Long = 0,
    val avgFrameMs: Long = 0,
    val excludedFromCapture: Boolean = false,
    val clickThrough: Boolean = false,
    val error: String? = null,
)

/** Runs one [ScreenGuardLoop] per monitor on a background thread. */
class ScreenGuardService(
    private val decider: FrameDecider,
    private val intervalMs: Long = 500,
    private val onShield: (ProtectionLevel) -> Unit = {},
) {
    private class Screen(val loop: ScreenGuardLoop, val shield: WindowsShield)

    @Volatile private var screens: List<Screen> = emptyList()
    @Volatile private var thread: Thread? = null
    @Volatile private var running = false
    @Volatile private var totalMs = 0L
    @Volatile private var ticks = 0L
    @Volatile private var error: String? = null

    val isRunning get() = running

    @Synchronized
    fun start(): Result<Unit> = runCatching {
        if (running) return@runCatching
        check(!GraphicsEnvironment.isHeadless()) { "No screen available" }
        val devices = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
        check(devices.isNotEmpty()) { "No screen found" }
        screens = devices.map { d ->
            val shield = WindowsShield(WindowsShield.workArea(d))
            Screen(ScreenGuardLoop(RobotFrameSource(d), decider, shield), shield)
        }
        error = null; totalMs = 0; ticks = 0
        running = true
        thread = Thread({ runLoop() }, "17pi-screen-guard").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1; start() }
    }

    @Synchronized
    fun stop() {
        running = false
        thread?.join(3_000)
        thread = null
        screens.forEach { it.loop.stop(); it.shield.dispose() }
        screens = emptyList()
    }

    fun status(): GuardStatus {
        val s = screens
        return GuardStatus(
            running = running,
            screens = s.size,
            level = s.fold(ProtectionLevel.ALLOW) { acc, x -> acc.stricter(x.loop.level) },
            framesAnalysed = s.sumOf { it.loop.framesAnalysed },
            framesUnavailable = s.sumOf { it.loop.framesUnavailable },
            shieldEvents = s.sumOf { it.loop.shieldEvents },
            avgFrameMs = if (ticks == 0L) 0 else totalMs / ticks,
            excludedFromCapture = s.isNotEmpty() && s.all { it.shield.excludedFromCapture },
            clickThrough = s.isNotEmpty() && s.all { it.shield.clickThrough },
            error = error,
        )
    }

    private fun runLoop() {
        while (running) {
            val started = System.nanoTime()
            for (s in screens) {
                if (!running) break
                val before = s.loop.shieldEvents
                runCatching { s.loop.tick() }.onFailure { error = it.message ?: it.javaClass.simpleName }
                if (s.loop.shieldEvents > before) onShield(s.loop.level)
            }
            val ms = (System.nanoTime() - started) / 1_000_000
            totalMs += ms; ticks++
            val wait = intervalMs - ms
            if (wait > 0) runCatching { Thread.sleep(wait) }
        }
    }
}
