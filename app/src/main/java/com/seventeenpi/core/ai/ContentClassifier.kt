package com.seventeenpi.core.ai

import android.content.Context
import android.graphics.Bitmap
import com.seventeenpi.engine.ContentScores
import org.json.JSONObject

/** Whether a real model is available. The UI shows this honestly. */
sealed interface ModelStatus {
    data object NotInstalled : ModelStatus
    data class Ready(val name: String, val inputSize: Int) : ModelStatus
    data class Failed(val message: String) : ModelStatus
}

/**
 * Independent, swappable classification interface. Any on-device model that can
 * produce [ContentScores] can be plugged in without touching the rest of the app.
 */
interface ContentClassifier {
    val status: ModelStatus

    /** Returns null when no model is available — callers must not invent a result. */
    suspend fun classify(bitmap: Bitmap): ContentScores?

    /** Square input edge the model expects (used to decode images efficiently). */
    val inputSize: Int

    fun close()
}

data class ModelConfig(
    val file: String,
    val labels: List<String>,
    val normalization: Normalization,
    val name: String,
) {
    enum class Normalization { ZERO_ONE, MINUS_ONE_ONE, NONE }

    companion object {
        const val CONFIG_ASSET = "models/model.json"

        fun load(context: Context): ModelConfig? = try {
            val json = context.assets.open(CONFIG_ASSET).bufferedReader().use { JSONObject(it.readText()) }
            val labels = json.getJSONArray("labels").let { arr -> List(arr.length()) { arr.getString(it) } }
            ModelConfig(
                file = json.getString("file"),
                labels = labels,
                normalization = when (json.optString("normalization", "zero_one")) {
                    "minus_one_one" -> Normalization.MINUS_ONE_ONE
                    "none" -> Normalization.NONE
                    else -> Normalization.ZERO_ONE
                },
                name = json.optString("name", "Custom model"),
            )
        } catch (e: Exception) {
            null
        }
    }
}
