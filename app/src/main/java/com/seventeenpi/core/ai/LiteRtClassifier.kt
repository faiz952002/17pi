package com.seventeenpi.core.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.seventeenpi.engine.ContentScores
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * On-device classifier running a TensorFlow Lite model through LiteRT.
 * Nothing is sent over the network. Bitmaps are read once and never stored.
 */
class LiteRtClassifier(context: Context) : ContentClassifier {

    private val mutex = Mutex()
    private var interpreter: Interpreter? = null
    private var config: ModelConfig? = null
    private var inputType: DataType = DataType.FLOAT32
    private var outputType: DataType = DataType.FLOAT32
    private var height = 224
    private var width = 224

    override var status: ModelStatus = ModelStatus.NotInstalled
        private set

    override val inputSize: Int get() = width

    init {
        val cfg = ModelConfig.load(context)
        if (cfg == null) {
            status = ModelStatus.Failed("models/model.json is missing or invalid")
        } else {
            try {
                val buffer = mapAsset(context, cfg.file)
                val options = Interpreter.Options().apply { setNumThreads(2) }
                val interp = Interpreter(buffer, options)
                val input = interp.getInputTensor(0)
                val shape = input.shape() // [1, H, W, 3]
                require(shape.size == 4 && shape[3] == 3) { "unsupported input shape ${shape.contentToString()}" }
                val outShape = interp.getOutputTensor(0).shape()
                require(outShape.last() == cfg.labels.size) {
                    "model has ${outShape.last()} outputs but ${cfg.labels.size} labels are configured"
                }
                height = shape[1]
                width = shape[2]
                inputType = input.dataType()
                outputType = interp.getOutputTensor(0).dataType()
                interpreter = interp
                config = cfg
                status = ModelStatus.Ready(cfg.name, width)
            } catch (e: FileNotFoundException) {
                status = ModelStatus.NotInstalled
            } catch (e: Exception) {
                Log.w(TAG, "Model failed to load", e)
                status = ModelStatus.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    override suspend fun classify(bitmap: Bitmap): ContentScores? {
        val interp = interpreter ?: return null
        val cfg = config ?: return null
        return withContext(Dispatchers.Default) {
            mutex.withLock {
                val scaled = Bitmap.createScaledBitmap(bitmap, width, height, true)
                val input = toInputBuffer(scaled, cfg.normalization)
                if (scaled !== bitmap) scaled.recycle()

                val probs = FloatArray(cfg.labels.size)
                if (outputType == DataType.UINT8) {
                    val out = Array(1) { ByteArray(cfg.labels.size) }
                    interp.run(input, out)
                    for (i in probs.indices) probs[i] = (out[0][i].toInt() and 0xFF) / 255f
                } else {
                    val out = Array(1) { FloatArray(cfg.labels.size) }
                    interp.run(input, out)
                    out[0].copyInto(probs)
                }
                ContentScores.fromFiveClass(cfg.labels, probs)
            }
        }
    }

    private fun toInputBuffer(bmp: Bitmap, norm: ModelConfig.Normalization): ByteBuffer {
        val pixels = IntArray(width * height)
        bmp.getPixels(pixels, 0, width, 0, 0, width, height)
        return if (inputType == DataType.UINT8) {
            ByteBuffer.allocateDirect(width * height * 3).order(ByteOrder.nativeOrder()).apply {
                for (p in pixels) {
                    put(((p shr 16) and 0xFF).toByte()); put(((p shr 8) and 0xFF).toByte()); put((p and 0xFF).toByte())
                }
                rewind()
            }
        } else {
            ByteBuffer.allocateDirect(width * height * 3 * 4).order(ByteOrder.nativeOrder()).apply {
                fun n(c: Int): Float = when (norm) {
                    ModelConfig.Normalization.ZERO_ONE -> c / 255f
                    ModelConfig.Normalization.MINUS_ONE_ONE -> c / 127.5f - 1f
                    ModelConfig.Normalization.NONE -> c.toFloat()
                }
                for (p in pixels) {
                    putFloat(n((p shr 16) and 0xFF)); putFloat(n((p shr 8) and 0xFF)); putFloat(n(p and 0xFF))
                }
                rewind()
            }
        }
    }

    override fun close() {
        interpreter?.close()
        interpreter = null
    }

    private fun mapAsset(context: Context, path: String): MappedByteBuffer {
        val fd = context.assets.openFd(path) // throws FileNotFoundException when absent
        return fd.use {
            FileInputStream(it.fileDescriptor).channel.use { ch ->
                ch.map(FileChannel.MapMode.READ_ONLY, it.startOffset, it.declaredLength)
            }
        }
    }

    companion object { private const val TAG = "17pi.LiteRt" }
}
