package com.seventeenpi

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seventeenpi.data.repositories.ProtectionTotals
import com.seventeenpi.feature.protection.StatisticsPage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/** The Statistics page in the owner's picture look (all zero, as in the picture); logs a screenshot. */
@RunWith(AndroidJUnit4::class)
class StatisticsLookTest {
    @get:Rule val rule = createComposeRule()

    @Test fun statisticsAsInThePicture() {
        var cleared = false
        rule.setContent { StatisticsPage(ProtectionTotals(), 0, {}, { cleared = true }, {}) }
        rule.onNodeWithText("Statistics").assertExists()
        rule.onNodeWithText("BY LAYER").assertExists()
        rule.onNodeWithText("Screen Guard blurred").assertExists()
        rule.onNodeWithText("Only the time", substring = true).assertExists()
        shot("statistics")
        rule.onNodeWithText("Clear statistics").performScrollToAndClick()
        rule.runOnIdle { assert(cleared) }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performScrollToAndClick() {
        performScrollTo(); performClick()
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        val full = try { rule.onRoot().captureToImage().asAndroidBitmap() } catch (e: Throwable) { Log.w("PI17SHOT", "screenshot $name skipped: ${e.message}"); return }
        val w = full.width
        val small = Bitmap.createScaledBitmap(full, w, full.height * w / full.width, true)
        val bytes = ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 93, it) }.toByteArray()
        val chunks = Base64.encodeToString(bytes, Base64.NO_WRAP).chunked(3000)
        chunks.forEachIndexed { i, c -> Log.i("PI17SHOT", "$name ${i + 1}/${chunks.size} $c") }
    }
}
