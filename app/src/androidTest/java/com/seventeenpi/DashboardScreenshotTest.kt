package com.seventeenpi

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seventeenpi.core.ai.ModelStatus
import com.seventeenpi.data.repositories.ProtectionTotals
import com.seventeenpi.feature.dashboard.DashboardNav
import com.seventeenpi.feature.dashboard.DashboardScreen
import com.seventeenpi.feature.dashboard.ProtectionUiState
import com.seventeenpi.ui.components.MainTab
import com.seventeenpi.ui.components.NeonBackground
import com.seventeenpi.ui.components.NeonBottomBar
import com.seventeenpi.ui.theme.SeventeenPiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/**
 * Renders the dashboard on the emulator and checks every section is there. It also writes small
 * JPEG screenshots to logcat (tag PI17SHOT) so the design can be compared with the reference in CI.
 * The state shown is a test state, not real data.
 */
@RunWith(AndroidJUnit4::class)
class DashboardScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val nop = {}

    @Test fun dashboardShowsAllSections() {
        val state = ProtectionUiState(
            totals = ProtectionTotals(blocked = 12, blurred = 3),
            vpnRunning = true, screenRunning = true,
            model = ModelStatus.Ready("nsfw", 224), batteryUnrestricted = true,
        ).let { it.copy(settings = it.settings.copy(websiteProtection = true)) }
        rule.setContent {
            SeventeenPiTheme {
                NeonBackground {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            DashboardScreen(state, DashboardNav(nop, nop, nop, nop, nop, nop, nop, nop))
                        }
                        NeonBottomBar(MainTab.HOME) {}
                    }
                }
            }
        }
        rule.onNodeWithText("You're Protected!").assertExists()
        rule.onNodeWithText("All Active").assertExists()
        shot("top")
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("Personal Development"))
        shot("middle")
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("Small Steps. Big Change."))
        rule.onNodeWithText("Your Progress").assertExists()
        rule.onNodeWithText("Device Status").assertExists()
        shot("bottom")
    }

    /** Best effort: window capture can time out on a slow CI emulator; the assertions above still decide the test. */
    private fun shot(name: String) {
        rule.waitForIdle()
        val full = try {
            rule.onRoot().captureToImage().asAndroidBitmap()
        } catch (e: Throwable) {
            Log.w("PI17SHOT", "screenshot $name skipped: ${e.message}")
            return
        }
        val w = 400
        val small = Bitmap.createScaledBitmap(full, w, full.height * w / full.width, true)
        val bytes = ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 72, it) }.toByteArray()
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val chunks = b64.chunked(3000)
        chunks.forEachIndexed { i, c -> Log.i("PI17SHOT", "$name ${i + 1}/${chunks.size} $c") }
    }
}
