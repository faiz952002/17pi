package com.seventeenpi.data.repositories

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.seventeenpi.core.ai.AnalysisResult
import com.seventeenpi.core.ai.MediaAnalyzer
import com.seventeenpi.core.security.LocalCrypto
import com.seventeenpi.data.db.AppDatabase
import com.seventeenpi.data.db.EventSource
import com.seventeenpi.data.db.MediaItemEntity
import com.seventeenpi.engine.PermanentProtection
import com.seventeenpi.engine.ProtectionLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class MediaItem(
    val id: Long,
    val uri: Uri?,
    val isVideo: Boolean,
    val level: ProtectionLevel,
    val analyzedAt: Long,
    val framesAnalysed: Int,
)

sealed interface ScanOutcome {
    data class Done(val level: ProtectionLevel) : ScanOutcome
    data object ModelUnavailable : ScanOutcome
    data class Failed(val reason: String) : ScanOutcome
}

/**
 * Local Media Protection (Module D). Original files are never modified, copied or uploaded.
 * Only an encrypted reference and the resulting level are stored.
 */
class MediaRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val crypto: LocalCrypto,
    private val analyzer: MediaAnalyzer,
    private val stats: StatsRepository,
) {
    val items: Flow<List<MediaItem>> = db.media().all().map { list ->
        list.map { e ->
            MediaItem(
                id = e.id,
                uri = crypto.decrypt(e.encryptedUri)?.let(Uri::parse),
                isVideo = e.isVideo,
                level = PermanentProtection.parseStored(e.level) ?: ProtectionLevel.BLOCK,
                analyzedAt = e.analyzedAt,
                framesAnalysed = e.framesAnalysed,
            )
        }
    }

    val lastScanAt: Flow<Long?> = db.media().lastAnalyzedAt()

    suspend fun scan(uri: Uri, isVideo: Boolean): ScanOutcome {
        // Keep read access across restarts for picker URIs, where the platform allows it.
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }

        val result = analyzer.analyze(uri, isVideo)
        val newLevel = when (result) {
            is AnalysisResult.ModelUnavailable -> return ScanOutcome.ModelUnavailable
            is AnalysisResult.Unreadable -> return ScanOutcome.Failed(result.reason)
            else -> result.level!!
        }
        val frames = (result as? AnalysisResult.Video)?.decision?.framesAnalysed ?: 1

        val hash = LocalCrypto.hash(uri.toString())
        val existing = db.media().byHash(hash)
        // Permanent protection: a stored level is never relaxed by a later scan,
        // and an unreadable stored level fails closed to BLOCK.
        val oldLevel = PermanentProtection.parseStored(existing?.level)
        val finalLevel = PermanentProtection.merge(oldLevel, newLevel)

        db.media().upsert(
            MediaItemEntity(
                id = existing?.id ?: 0,
                uriHash = hash,
                encryptedUri = crypto.encrypt(uri.toString()),
                isVideo = isVideo,
                level = finalLevel.name,
                analyzedAt = System.currentTimeMillis(),
                framesAnalysed = frames,
            ),
        )
        if (PermanentProtection.shouldRecordEvent(oldLevel, finalLevel)) stats.record(EventSource.MEDIA, finalLevel)
        return ScanOutcome.Done(finalLevel)
    }

    /** Removes the record only. The original file is untouched. */
    suspend fun forget(id: Long) = db.media().delete(id)

    suspend fun clear() = db.media().clear()
}
