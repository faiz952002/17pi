package com.seventeenpi

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seventeenpi.core.ai.LiteRtClassifier
import com.seventeenpi.core.ai.ModelStatus
import com.seventeenpi.engine.ThresholdPolicy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Loads the bundled TFLite model through the real app code path (LiteRT) and runs inference.
 * Uses only synthetic images (solid colour, gradient) — no real photos.
 * Skipped when the APK was built without the model.
 */
@RunWith(AndroidJUnit4::class)
class ClassifierOnDeviceTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun modelBundled() = runCatching { ctx.assets.openFd("models/nsfw.tflite").close() }.isSuccess

    @Test fun modelLoadsAndReportsReady() {
        assumeTrue("model not bundled in this build", modelBundled())
        val c = LiteRtClassifier(ctx)
        val s = c.status
        assertTrue("status was $s", s is ModelStatus.Ready)
        assertEquals(224, c.inputSize)
        c.close()
    }

    @Test fun inferenceReturnsValidScores() = runBlocking {
        assumeTrue("model not bundled in this build", modelBundled())
        val c = LiteRtClassifier(ctx)
        val images = listOf(solid(Color.GRAY), solid(Color.WHITE), gradient())
        for (bmp in images) {
            val scores = c.classify(bmp)
            assertNotNull(scores)
            scores!!
            for (v in listOf(scores.explicit, scores.suggestive, scores.safe)) assertTrue(v in 0f..1f)
            // All five classes are covered by the three groups, so they sum to ~1.
            assertEquals(1f, scores.explicit + scores.suggestive + scores.safe, 0.02f)
            ThresholdPolicy().decide(scores) // must not throw
        }
        c.close()
    }

    @Test fun nonSquareAndLargeBitmapsAreHandled() = runBlocking {
        assumeTrue("model not bundled in this build", modelBundled())
        val c = LiteRtClassifier(ctx)
        assertNotNull(c.classify(Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888)))
        assertNotNull(c.classify(Bitmap.createBitmap(50, 400, Bitmap.Config.ARGB_8888)))
        c.close()
    }

    private fun solid(color: Int) = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    private fun gradient() = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).apply {
        for (y in 0 until 256) for (x in 0 until 256) setPixel(x, y, Color.rgb(x, y, (x + y) / 2))
    }
}
