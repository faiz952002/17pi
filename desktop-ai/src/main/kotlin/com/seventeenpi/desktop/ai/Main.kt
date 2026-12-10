package com.seventeenpi.desktop.ai

import com.seventeenpi.engine.ThresholdConfig
import com.seventeenpi.engine.ThresholdPolicy
import java.io.File
import java.nio.file.Paths
import kotlin.system.exitProcess

private const val USAGE = """17pi image check (on-device, nothing is uploaded or saved)

Usage:
  seventeenpi-ai classify --model nsfw.onnx [--strict] IMAGE...

Prints ALLOW / BLUR / BLOCK for each image. Images are only read, never changed or copied."""

/** Same presets as the Android app's Sensitivity setting. */
val STANDARD = ThresholdConfig(blockExplicit = 0.80f, blurExplicit = 0.45f, blurSuggestive = 0.70f)
val STRICT = ThresholdConfig(blockExplicit = 0.65f, blurExplicit = 0.30f, blurSuggestive = 0.55f)

fun main(args: Array<String>) {
    if (args.isEmpty() || args[0] != "classify") { println(USAGE); return }
    var model: String? = null
    var strict = false
    val files = ArrayList<File>()
    val it = args.drop(1).iterator()
    while (it.hasNext()) {
        when (val a = it.next()) {
            "--model" -> model = it.next()
            "--strict" -> strict = true
            else -> files += File(a)
        }
    }
    if (model == null || files.isEmpty()) { System.err.println(USAGE); exitProcess(2) }

    val classifier = OnnxClassifier.load(Paths.get(model)).getOrElse {
        System.err.println("Could not load model: ${it.message}"); exitProcess(1)
    }
    val policy = ThresholdPolicy(if (strict) STRICT else STANDARD)
    classifier.use { c ->
        for (f in files) {
            val d = c.decide(f, policy)
            if (d == null) {
                println("${f.name}: not a readable image")
            } else {
                val s = d.scores
                println("${f.name}: ${d.level}  (explicit=%.2f suggestive=%.2f safe=%.2f)".format(s.explicit, s.suggestive, s.safe))
            }
        }
    }
}
