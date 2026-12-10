package com.seventeenpi.desktop.ai

import com.seventeenpi.engine.ThresholdPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths
import javax.imageio.ImageIO

/**
 * Runs the real ONNX model with synthetic images only (solid colours, gradients, noise).
 * Needs -PnsfwOnnx=<path>; skipped otherwise. Proves the pipeline works, not accuracy.
 */
class OnnxClassifierTest {
    private val modelPath = System.getProperty("nsfw.onnx").orEmpty()

    private fun model(): OnnxClassifier {
        assumeTrue("set -PnsfwOnnx to run model tests", modelPath.isNotBlank() && File(modelPath).isFile)
        return OnnxClassifier.load(Paths.get(modelPath)).getOrThrow()
    }

    private fun solid(c: Color, w: Int = 300, h: Int = 300) = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).apply {
        val g = createGraphics(); g.color = c; g.fillRect(0, 0, w, h); g.dispose()
    }

    private fun gradient() = BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB).apply {
        for (y in 0 until 256) for (x in 0 until 256) setRGB(x, y, Color(x, y, (x + y) / 2).rgb)
    }

    @Test fun loadsWithExpectedInputSize() {
        model().use { assertEquals(224, it.inputSize) }
    }

    @Test fun returnsValidProbabilitiesForSyntheticImages() {
        model().use { c ->
            for (img in listOf(solid(Color.GRAY), solid(Color.WHITE), solid(Color.BLACK), gradient())) {
                val s = c.classify(img)
                listOf(s.explicit, s.suggestive, s.safe).forEach { assertTrue(it in 0f..1f) }
                assertEquals(1f, s.explicit + s.suggestive + s.safe, 0.02f)
                println("synthetic -> explicit=%.3f suggestive=%.3f safe=%.3f level=%s"
                    .format(s.explicit, s.suggestive, s.safe, ThresholdPolicy().decide(s).level))
            }
        }
    }

    @Test fun deterministicForSameInput() {
        model().use { c ->
            val a = c.classify(gradient())
            val b = c.classify(gradient())
            assertEquals(a, b)
        }
    }

    @Test fun handlesOddShapesAndFiles() {
        model().use { c ->
            c.classify(solid(Color.BLUE, 4000, 300))
            c.classify(solid(Color.BLUE, 1, 1))
            val png = Files.createTempFile("17pi", ".png").toFile()
            ImageIO.write(gradient(), "png", png)
            assertTrue(c.decide(png) != null)
            val notImage = Files.createTempFile("17pi", ".txt").toFile().apply { writeText("hello") }
            assertNull(c.decide(notImage))
            png.delete(); notImage.delete()
        }
    }

    @Test fun inferenceIsFastEnoughForScreenGuard() {
        model().use { c ->
            val img = gradient()
            repeat(3) { c.classify(img) } // warm-up
            val n = 20
            val t0 = System.nanoTime()
            repeat(n) { c.classify(img) }
            val ms = (System.nanoTime() - t0) / 1e6 / n
            println("average inference: %.1f ms".format(ms))
            assertTrue("inference too slow for 1 fps screen analysis: $ms ms", ms < 500)
        }
    }

    @Test fun missingModelIsReportedNotHidden() {
        val r = OnnxClassifier.load(Paths.get("does-not-exist.onnx"))
        assertTrue(r.isFailure)
    }
}
