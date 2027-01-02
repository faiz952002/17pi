package com.seventeenpi

import android.app.Application
import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seventeenpi.data.repositories.AppSettings
import com.seventeenpi.feature.dashboard.ProtectionUiState
import com.seventeenpi.feature.dashboard.ProtectionViewModel
import com.seventeenpi.feature.protection.LockGlassCard
import com.seventeenpi.feature.protection.ProtectionPage
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/** The Protection page in the owner's picture look, locked, nothing running (as in the picture); logs a screenshot. */
@RunWith(AndroidJUnit4::class)
class ProtectionLookTest {
    @get:Rule val rule = createComposeRule()

    @Test fun lockedPageAsInThePicture() {
        val vm = ProtectionViewModel(ApplicationProvider.getApplicationContext<Application>())
        val state = ProtectionUiState(settings = AppSettings(pornLock = true, lockWaitDays = 1))
        rule.setContent {
            ProtectionPage({}, lockCard = { LockGlassCard(state, vm, {}, {}) }) { PiCard { Note("Website protection and the rest follow here.") } }
        }
        rule.onNodeWithText("PORN PROTECTION LOCK").assertExists()
        rule.onNodeWithText("NOT blocked now").assertExists()
        rule.onNodeWithText("Start Screen Guard").assertExists()
        rule.onNodeWithText("Request unlock", substring = true).assertExists()
        rule.onNodeWithText("Safe Mind", substring = true).assertExists()
        shot("protection")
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
