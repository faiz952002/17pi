package com.seventeenpi.desktop.app.guard

import com.seventeenpi.desktop.app.AppController
import com.seventeenpi.desktop.app.ModelState
import com.seventeenpi.engine.ProtectionLevel
import java.awt.Color
import java.awt.Rectangle
import java.awt.Robot
import java.awt.image.BufferedImage
import java.io.File
import javax.swing.JPanel
import javax.swing.JWindow
import kotlin.math.abs

/**
 * CI check for Screen Guard on a real Windows desktop (no explicit pictures involved):
 *  1. A magenta test window is shown, the shield is put over it, and the screen is read back.
 *     If the shield is hidden from capture we read magenta (the guard can see under its own cover).
 *  2. The real guard runs for a few seconds with the real model; it must analyse frames without errors.
 * Results go to %TEMP%\17pi-guard.txt.
 */
object GuardSelfTest {
    fun run(c: AppController): Int {
        val out = File(System.getProperty("java.io.tmpdir"), "17pi-guard.txt")
        return try {
            check(c.model is ModelState.Ready) { "model not ready: ${c.model}" }
            val area = Rectangle(140, 140, 420, 300)
            val magenta = Color(255, 0, 255)
            lateinit var content: JWindow
            WindowsShield.onEdt {
                content = JWindow().apply {
                    bounds = area
                    contentPane = JPanel().apply { background = magenta }
                    isAlwaysOnTop = true
                    isVisible = true
                }
            }
            Thread.sleep(800)
            val robot = Robot()
            val cx = area.x + area.width / 2
            val cy = area.y + area.height / 2
            val before = robot.getPixelColor(cx, cy)

            val shield = WindowsShield(area)
            shield.show(ProtectionLevel.BLOCK, BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB))
            Thread.sleep(800)
            val withShield = robot.getPixelColor(cx, cy)
            val excluded = shield.excludedFromCapture
            val clickThrough = shield.clickThrough
            shield.dispose()
            WindowsShield.onEdt { content.dispose() }

            val captureWorks = close(before, magenta)
            val seesUnderShield = close(withShield, magenta)

            c.setScreenGuard(true)
            Thread.sleep(4_000)
            c.refresh()
            val st = c.guardStatus
            c.setScreenGuard(false)

            val ok = st.framesAnalysed > 0 && st.error == null && c.guardMessage == null
            out.writeText(
                buildString {
                    appendLine("GUARD ${if (ok) "OK" else "FAIL"}")
                    appendLine("capture: works=$captureWorks content=${hex(before)} withShield=${hex(withShield)} seesUnderShield=$seesUnderShield")
                    appendLine("shield: excludedFromCapture=$excluded clickThrough=$clickThrough")
                    appendLine("loop: screens=${st.screens} frames=${st.framesAnalysed} unavailable=${st.framesUnavailable} avgMs=${st.avgFrameMs} level=${st.level} error=${st.error} message=${c.guardMessage}")
                },
            )
            if (ok) 0 else 1
        } catch (e: Throwable) {
            runCatching { out.writeText("GUARD FAIL\nerror: ${e.javaClass.simpleName}: ${e.message}\n") }
            2
        }
    }

    private fun close(a: Color, b: Color) = abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue) < 40
    private fun hex(c: Color) = "#%02x%02x%02x".format(c.red, c.green, c.blue)
}
