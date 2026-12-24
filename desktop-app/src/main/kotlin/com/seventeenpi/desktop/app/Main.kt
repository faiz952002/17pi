package com.seventeenpi.desktop.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.res.useResource
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.runtime.remember
import com.seventeenpi.desktop.app.guard.GuardSelfTest
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import kotlin.system.exitProcess
import com.seventeenpi.desktop.app.service.ServiceConfig
import com.seventeenpi.desktop.app.service.ServiceInstaller
import com.seventeenpi.desktop.app.service.ServiceLog
import com.seventeenpi.desktop.app.service.WindowsServiceHost
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.seventeenpi.desktop.app.ui.AppUi
import com.seventeenpi.desktop.app.ui.PiScheme
import kotlinx.coroutines.delay
import java.io.File

fun main(args: Array<String>) {
    val smokeTest = "--smoke-test" in args
    // Phase 2.5: the same launcher is the Windows service and its installer. No window, no AI model here.
    when {
        "--service" in args -> exitProcess(WindowsServiceHost.run())
        "--install-service" in args -> exitProcess(
            ServiceInstaller.install(ServiceConfig.fromArgs(args)).fold({ 0 }, { ServiceLog.write("install failed: ${it.message}"); 1 }),
        )
        "--uninstall-service" in args -> exitProcess(
            ServiceInstaller.uninstall().fold({ 0 }, { ServiceLog.write("uninstall failed: ${it.message}"); 1 }),
        )
    }
    val controller = AppController()
    if ("--guard-test" in args) {
        // CI check for Screen Guard on a real Windows desktop; writes %TEMP%\17pi-guard.txt.
        val code = GuardSelfTest.run(controller)
        controller.shutdown()
        exitProcess(code)
    }
    application {
        if (controller.guardStatus.running) {
            val icon = remember { BitmapPainter(trayIcon().toComposeImageBitmap()) }
            Tray(icon = icon, tooltip = "17π Screen Guard is on")
        }
        Window(
            onCloseRequest = {
                controller.shutdown() // restores Windows DNS before exiting
                exitApplication()
            },
            title = "17π",
            icon = remember { BitmapPainter(useResource("icon.png", ::loadImageBitmap)) },
            state = rememberWindowState(size = DpSize(1120.dp, 760.dp)),
        ) {
            MaterialTheme(colorScheme = PiScheme) { AppUi(controller) }
            LaunchedEffect(Unit) {
                while (true) {
                    controller.refresh()
                    delay(1_000)
                }
            }
            if (smokeTest) {
                // CI check: the real window opened, the model loaded, then exit cleanly.
                LaunchedEffect(Unit) {
                    delay(5_000)
                    val model = when (val m = controller.model) {
                        is ModelState.Ready -> "Ready(${m.classifier.inputSize})"
                        ModelState.Missing -> "Missing"
                        is ModelState.Failed -> "Failed(${m.message})"
                    }
                    File(System.getProperty("java.io.tmpdir"), "17pi-smoke.txt").writeText("SMOKE OK model=$model web=${controller.webState.status}\n")
                    controller.shutdown()
                    exitApplication()
                }
            }
        }
    }
}

/** A small green circle with "π" for the system tray. */
private fun trayIcon(): BufferedImage = BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB).apply {
    val g = createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.color = Color(0x1B, 0x7F, 0x4C)
    g.fillOval(0, 0, 32, 32)
    g.color = Color.WHITE
    g.font = java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 20)
    val w = g.fontMetrics.stringWidth("π")
    g.drawString("π", (32 - w) / 2, 23)
    g.dispose()
}
