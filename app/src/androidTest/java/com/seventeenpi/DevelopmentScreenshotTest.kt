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
import com.seventeenpi.feature.growth.DevelopmentContent
import com.seventeenpi.feature.growth.GrowthNav
import com.seventeenpi.feature.growth.GrowthUi
import com.seventeenpi.ui.theme.SeventeenPiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/** The Personal Development hub with empty (real, nothing logged) data: every card opens its page; logs a screenshot. */
@RunWith(AndroidJUnit4::class)
class DevelopmentScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun hubRendersAndNavigates() {
        val opened = mutableListOf<String>()
        rule.setContent {
            SeventeenPiTheme {
                DevelopmentContent(GrowthUi(), GrowthNav({ opened += "skills" }, { opened += "goals" }, { opened += "mind" }, { opened += "productivity" }) { opened += it })
            }
        }
        rule.onNodeWithText("Days all goals met: ", substring = true).assertExists()
        shot("development")
        rule.onNodeWithText("Start with one habit or one task", substring = true).assertExists()
        com.seventeenpi.feature.growth.LIFE_CARDS.forEach { rule.onNodeWithText(it.title).performScrollTo().performClick() }
        rule.onNodeWithText("Personalise, reminders and backup").performScrollTo().performClick()
        assertEquals(com.seventeenpi.feature.growth.LIFE_CARDS.map { it.key } + "settings", opened)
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
