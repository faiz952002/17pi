package com.seventeenpi.desktop.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import com.seventeenpi.engine.ContentScores
import com.seventeenpi.engine.ImageDecision
import com.seventeenpi.engine.ThresholdPolicy
import java.awt.image.BufferedImage
import java.io.File
import java.nio.FloatBuffer
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO

/**
 * Desktop counterpart of the Android LiteRtClassifier: same model (exported to ONNX),
 * same labels, same [ContentScores] mapping, so decisions match across platforms.
 * Runs on the CPU, entirely offline.
 */
class OnnxClassifier private constructor(
    private val env: OrtEnvironment,
    private val session: OrtSession,
    private val inputName: String,
    val inputSize: Int,
    private val labels: List<String>,
    private val norm: Normalization,
) : AutoCloseable {

    @Synchronized
    fun classify(image: BufferedImage): ContentScores {
        val data = ImagePreprocessor.toNhwc(image, inputSize, norm)
        OnnxTensor.createTensor(env, FloatBuffer.wrap(data), longArrayOf(1, inputSize.toLong(), inputSize.toLong(), 3)).use { t ->
            session.run(mapOf(inputName to t)).use { result ->
                @Suppress("UNCHECKED_CAST")
                val probs = (result[0].value as Array<FloatArray>)[0]
                require(probs.size == labels.size) { "model returned ${probs.size} values, expected ${labels.size}" }
                return ContentScores.fromFiveClass(labels, probs)
            }
        }
    }

    /** Classifies an image file. Returns null if the file is not a readable image. */
    fun decide(file: File, policy: ThresholdPolicy = ThresholdPolicy()): ImageDecision? {
        val img = runCatching { ImageIO.read(file) }.getOrNull() ?: return null
        return policy.decide(classify(img))
    }

    override fun close() = session.close()

    companion object {
        val DEFAULT_LABELS = listOf("drawings", "hentai", "neutral", "porn", "sexy")

        fun load(
            model: Path,
            labels: List<String> = DEFAULT_LABELS,
            norm: Normalization = Normalization.ZERO_ONE,
            threads: Int = 2,
        ): Result<OnnxClassifier> = runCatching {
            require(Files.isRegularFile(model)) { "Model not found: $model" }
            val env = OrtEnvironment.getEnvironment()
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(threads) // keep laptops cool: 2 threads is plenty for 224 px
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            val session = env.createSession(model.toString(), opts)
            val (name, info) = session.inputInfo.entries.first().let { it.key to it.value.info as TensorInfo }
            val shape = info.shape // [-1, 224, 224, 3]
            require(shape.size == 4 && shape[3] == 3L && shape[1] == shape[2] && shape[1] > 0) {
                "Unsupported model input shape ${shape.contentToString()}"
            }
            OnnxClassifier(env, session, name, shape[1].toInt(), labels, norm)
        }
    }
}
