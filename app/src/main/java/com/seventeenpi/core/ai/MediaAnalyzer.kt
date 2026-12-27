package com.seventeenpi.core.ai

import com.seventeenpi.engine.ScreenTiles
import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.seventeenpi.engine.ImageDecision
import com.seventeenpi.engine.ProtectionLevel
import com.seventeenpi.engine.TemporalAggregator
import com.seventeenpi.engine.ThresholdPolicy
import com.seventeenpi.engine.VideoDecision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

sealed interface AnalysisResult {
    data class Image(val decision: ImageDecision) : AnalysisResult
    data class Video(val decision: VideoDecision) : AnalysisResult
    data object ModelUnavailable : AnalysisResult
    data class Unreadable(val reason: String) : AnalysisResult

    val level: ProtectionLevel?
        get() = when (this) {
            is Image -> decision.level
            is Video -> decision.level
            else -> null
        }
}

/**
 * Analyses user-selected images and videos entirely on-device.
 * Decoded pixels live only in memory for the duration of one inference.
 */
class MediaAnalyzer(
    private val context: Context,
    private val classifier: ContentClassifier,
    private val policyProvider: () -> ThresholdPolicy,
    private val aggregator: TemporalAggregator = TemporalAggregator(),
) {
    private val resolver: ContentResolver get() = context.contentResolver

    suspend fun analyze(uri: Uri, isVideo: Boolean): AnalysisResult {
        if (classifier.status !is ModelStatus.Ready) return AnalysisResult.ModelUnavailable
        return if (isVideo) analyzeVideo(uri) else analyzeImage(uri)
    }

    suspend fun analyzeBitmap(bitmap: Bitmap): ImageDecision? {
        val scores = classifier.classify(bitmap) ?: return null
        return policyProvider().decide(scores)
    }

    /**
     * Screen Guard: the whole screen plus a grid of tiles (see [ScreenTiles]); the strictest wins.
     * Tiles are temporary bitmaps, recycled at once; nothing is kept.
     */
    suspend fun analyzeScreen(screen: Bitmap): ImageDecision? {
        val policy = ThresholdPolicy(policyProvider().config.forScreen())
        var worst: ImageDecision? = null
        for (t in ScreenTiles.of(screen.width, screen.height)) {
            val whole = t.width == screen.width && t.height == screen.height
            val region = if (whole) screen else Bitmap.createBitmap(screen, t.x, t.y, t.width, t.height)
            val scores = try { classifier.classify(region) } finally { if (!whole) region.recycle() } ?: continue
            val d = policy.decide(scores)
            if (worst == null || d.level.ordinal > worst.level.ordinal) worst = d
            if (d.level == ProtectionLevel.BLOCK) break
        }
        return worst
    }

    /**
     * Screen Guard, part by part: the decision for the whole screen and for each tile of [ScreenTiles], so only the
     * parts that are flagged get blurred. Tiles are temporary bitmaps, recycled at once.
     */
    suspend fun analyzeScreenTiles(screen: Bitmap): List<Pair<ScreenTiles.Tile, ImageDecision>> {
        val policy = ThresholdPolicy(policyProvider().config.forScreen())
        val out = ArrayList<Pair<ScreenTiles.Tile, ImageDecision>>()
        for (t in ScreenTiles.of(screen.width, screen.height)) {
            val whole = t.width == screen.width && t.height == screen.height
            val region = if (whole) screen else Bitmap.createBitmap(screen, t.x, t.y, t.width, t.height)
            val scores = try { classifier.classify(region) } finally { if (!whole) region.recycle() } ?: continue
            out += t to policy.decide(scores)
        }
        return out
    }

    private suspend fun analyzeImage(uri: Uri): AnalysisResult {
        val bmp = withContext(Dispatchers.IO) { decodeSampled(uri, classifier.inputSize * 2) }
            ?: return AnalysisResult.Unreadable("Could not decode image")
        return try {
            val d = analyzeBitmap(bmp) ?: return AnalysisResult.ModelUnavailable
            AnalysisResult.Image(d)
        } finally {
            bmp.recycle()
        }
    }

    private suspend fun analyzeVideo(uri: Uri): AnalysisResult = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?: return@withContext AnalysisResult.Unreadable("Unknown video duration")
            val sampleCount = min(MAX_FRAMES, max(1, (durationMs / MIN_SAMPLE_GAP_MS).toInt()))
            val step = durationMs / (sampleCount + 1)
            val levels = ArrayList<ProtectionLevel>(sampleCount)
            for (i in 1..sampleCount) {
                val tUs = step * i * 1000
                val frame = frameAt(retriever, tUs) ?: continue
                try {
                    val d = analyzeBitmap(frame) ?: return@withContext AnalysisResult.ModelUnavailable
                    levels += d.level
                } finally {
                    frame.recycle()
                }
            }
            if (levels.isEmpty()) AnalysisResult.Unreadable("No frames could be read")
            else AnalysisResult.Video(aggregator.aggregate(levels))
        } catch (e: Exception) {
            AnalysisResult.Unreadable(e.message ?: "Could not open video")
        } finally {
            retriever.release()
        }
    }

    private fun frameAt(r: MediaMetadataRetriever, timeUs: Long): Bitmap? {
        val target = classifier.inputSize * 2
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            r.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, target, target)
        } else {
            r.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } ?: return null
        return if (raw.config == Bitmap.Config.ARGB_8888) raw else raw.copy(Bitmap.Config.ARGB_8888, false).also { raw.recycle() }
    }

    /** Decodes into a software ARGB_8888 bitmap no larger than about [maxEdge] pixels. */
    fun decodeSampled(uri: Uri, maxEdge: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            null
        } else {
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }
    } catch (e: Exception) {
        null
    }

    companion object {
        const val MAX_FRAMES = 24
        const val MIN_SAMPLE_GAP_MS = 2_000L
    }
}
