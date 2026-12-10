package com.seventeenpi.feature.protection.media

import android.app.Application
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seventeenpi.container
import com.seventeenpi.core.ai.ModelStatus
import com.seventeenpi.core.security.PermanentBlur
import com.seventeenpi.data.repositories.MediaItem
import com.seventeenpi.data.repositories.ScanOutcome
import com.seventeenpi.engine.PermanentProtection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ScanProgress(val done: Int, val total: Int)

class MediaViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container

    val items: StateFlow<List<MediaItem>> = c.media.items
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _progress = MutableStateFlow<ScanProgress?>(null)
    val progress: StateFlow<ScanProgress?> = _progress.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val modelReady: Boolean get() = c.classifier.status is ModelStatus.Ready

    fun consumeMessage() { _message.value = null }

    fun scan(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (!modelReady) {
            _message.value = "The AI model is not installed yet, so nothing was scanned. See About 17π → AI model."
            return
        }
        viewModelScope.launch {
            var failed = 0
            _progress.value = ScanProgress(0, uris.size)
            uris.forEachIndexed { i, uri ->
                val isVideo = getApplication<Application>().contentResolver.getType(uri)?.startsWith("video/") == true
                when (c.media.scan(uri, isVideo)) {
                    is ScanOutcome.Failed, ScanOutcome.ModelUnavailable -> failed++
                    is ScanOutcome.Done -> Unit
                }
                _progress.value = ScanProgress(i + 1, uris.size)
            }
            _progress.value = null
            _message.value = if (failed == 0) "Scanned ${uris.size} item(s)." else "Scanned ${uris.size - failed}, could not read $failed."
        }
    }

    fun forget(id: Long) = viewModelScope.launch { c.media.forget(id) }

    /**
     * Returns the only preview the UI is allowed to show for an item:
     *  - ALLOW: a normal downscaled preview
     *  - BLUR:  an irreversibly blurred preview (no original pixels survive)
     *  - BLOCK: null — the UI shows a shield instead, never an image
     */
    suspend fun previewFor(item: MediaItem): Bitmap? = withContext(Dispatchers.IO) {
        val uri = item.uri ?: return@withContext null
        if (!PermanentProtection.mayShowPreview(item.level)) return@withContext null
        val src = (if (item.isVideo) videoFrame(uri) else c.mediaAnalyzer.decodeSampled(uri, 512)) ?: return@withContext null
        if (PermanentProtection.mayShowOriginal(item.level)) {
            src
        } else {
            PermanentBlur.fromBitmap(src).also { src.recycle() }
        }
    }

    private fun videoFrame(uri: Uri): Bitmap? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(getApplication(), uri)
            if (Build.VERSION.SDK_INT >= 27) r.getScaledFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 512, 512)
            else r.getFrameAtTime(1_000_000)
        } catch (e: Exception) {
            null
        } finally {
            r.release()
        }
    }
}
