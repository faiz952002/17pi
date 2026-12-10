package com.seventeenpi.desktop.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.seventeenpi.desktop.app.ui.AppUi
import com.seventeenpi.desktop.app.ui.PiScheme
import kotlinx.coroutines.delay
import java.io.File

fun main(args: Array<String>) {
    val smokeTest = "--smoke-test" in args
    val controller = AppController()
    application {
        Window(
            onCloseRequest = {
                controller.shutdown() // restores Windows DNS before exiting
                exitApplication()
            },
            title = "17π",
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
