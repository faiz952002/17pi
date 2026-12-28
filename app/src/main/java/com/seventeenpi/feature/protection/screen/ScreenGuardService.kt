package com.seventeenpi.feature.protection.screen

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.seventeenpi.R
import com.seventeenpi.container
import com.seventeenpi.core.ai.ModelStatus
import com.seventeenpi.core.common.Notifications
import com.seventeenpi.data.db.EventSource
import com.seventeenpi.engine.BlurStrength
import com.seventeenpi.engine.ImageDecision
import com.seventeenpi.engine.ScreenTiles
import com.seventeenpi.engine.ProtectionLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Module C — Cross-App Protection ("Screen Guard").
 *
 * Runs only after the user accepts Android's screen-capture dialog, always with a
 * visible notification. About once per second it takes the latest frame at low
 * resolution, classifies it on-device and immediately discards it. When explicit
 * content is found (twice in a row, or once when explicit), only those rows of the screen are blurred (RegionBlur).
 *
 * Honest limits (also shown in the app):
 *  - Apps that mark their windows secure (FLAG_SECURE: many banking, streaming and
 *    private-mode browser windows) appear black and cannot be analysed.
 *  - Detection takes ~1–3 s, so a picture can be briefly visible before it is blurred; after scrolling, again.
 *  - Rotation is handled by resizing the capture surface.
 *  - Android may end the session (e.g. screen lock on some versions); it must then be restarted.
 */
class ScreenGuardService : Service() {

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private val captureLock = Any()
    private var scope: CoroutineScope? = null
    /** After "Pause 1 min" in the notification: no analysis and no blur until this time. */
    @Volatile private var pausedUntil = 0L
    private lateinit var blur: RegionBlur

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        blur = RegionBlur(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val locked = runCatching { kotlinx.coroutines.runBlocking { container.settings.current().pornLock } }.getOrDefault(false)
        if (intent?.action == ACTION_STOP) {
            // under the porn-protection lock there is no ordinary OFF (ProtectionLock); "Request unlock" is in the app
            if (!locked) stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_PAUSE) {
            // "Pause 1 min" (in the notification): the person says a blur was wrong; only a count is kept
            pausedUntil = System.currentTimeMillis() + MISTAKE_PAUSE_MS
            blur.hide()
            container.appScope.launch { container.settings.addFalseAlarm() }
            return START_NOT_STICKY
        }
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data = intent?.let { IntentCompat.getParcelableExtra(it, EXTRA_DATA, Intent::class.java) }

        // Must be in the foreground with type mediaProjection before obtaining the projection
        // (and always promptly after startForegroundService, even if we then stop).
        val stop = PendingIntent.getService(
            this, 2, Intent(this, ScreenGuardService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        ServiceCompat.startForeground(
            this, Notifications.ID_SCREEN,
            Notifications.protection(
                this, getString(R.string.notif_screen_title), getString(R.string.notif_screen_text), if (locked) null else stop,
                "Pause 1 min" to PendingIntent.getService(this, 3, Intent(this, ScreenGuardService::class.java).setAction(ACTION_PAUSE), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            ),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0,
        )
        if (projection != null) return START_NOT_STICKY // already running
        if (data == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (container.classifier.status !is ModelStatus.Ready) {
            _lastError.value = "The AI model is not installed, so the screen cannot be analysed."
            stopSelf()
            return START_NOT_STICKY
        }

        val mpm = getSystemService(MediaProjectionManager::class.java)
        val mp = mpm.getMediaProjection(resultCode, data)
        if (mp == null) {
            _lastError.value = "Android did not grant screen access."
            stopSelf()
            return START_NOT_STICKY
        }
        projection = mp
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                _lastError.value = "Android ended the screen-analysis session."
                // Android (or the person, from the screen-sharing chip) can always end screen capture; under the lock
                // 17π says so at once, with a way to start it again (Android asks for consent again)
                if (runCatching { kotlinx.coroutines.runBlocking { container.settings.current().pornLock } }.getOrDefault(false)) { Notifications.lockedProtectionStopped(this@ScreenGuardService); com.seventeenpi.core.buddy.BuddyAlerts.send(this@ScreenGuardService, com.seventeenpi.core.buddy.BuddyAlerts.SCREEN_OFF) }
                stopSelf()
            }
        }, Handler(Looper.getMainLooper()))

        startCapture(mp)
        _isRunning.value = true
        _lastError.value = null
        return START_NOT_STICKY
    }

    /** Capture size (low resolution, same aspect as the real display) and matching density. */
    @Suppress("DEPRECATION")
    private fun captureSize(): Triple<Int, Int, Int> {
        val real = DisplayMetrics()
        getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(real)
        val w = CAPTURE_WIDTH
        val h = (CAPTURE_WIDTH.toFloat() * real.heightPixels / real.widthPixels.coerceAtLeast(1)).toInt().coerceAtLeast(1)
        val dpi = (real.densityDpi * w / real.widthPixels.coerceAtLeast(1)).coerceAtLeast(60)
        return Triple(w, h, dpi)
    }

    private fun startCapture(mp: MediaProjection) {
        val (w, h, dpi) = captureSize()
        val ir = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        synchronized(captureLock) { reader = ir }
        display = mp.createVirtualDisplay(
            "17pi-screen-guard", w, h, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, ir.surface, null, null,
        )

        val s = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope = s
        val power = getSystemService(PowerManager::class.java)
        s.launch {
            // Only the flagged parts of the screen are blurred (RegionBlur, one tile of ScreenTiles each), with no
            // message. A part is blurred when it is flagged twice in a row (one check per second), or once when it is
            // explicit. Android sends a new frame only when the screen changes, so a still screen keeps its last result.
            // While a blur is shown, the rest of the screen is compared each second: when it changes (scrolling, another
            // page) the blur goes and the new screen is checked.
            val streak = HashMap<ScreenTiles.Tile, Int>()
            var lastTiles: List<Pair<ScreenTiles.Tile, ImageDecision>> = emptyList()
            var held: Bitmap? = null   // the latest analysed frame, in memory only (never saved), for drawing the blur
            var shownSig: IntArray? = null
            var shownParts: List<Rect> = emptyList()
            var blackFrames = 0
            fun keep(b: Bitmap?) { if (held !== b) held?.recycle(); held = b }
            suspend fun clearBlur() { if (blur.isShowing) withContext(Dispatchers.Main) { blur.hide() }; shownSig = null; shownParts = emptyList() }
            while (isActive) {
                delay(SAMPLE_INTERVAL_MS)
                if (!power.isInteractive || System.currentTimeMillis() < pausedUntil) { clearBlur(); streak.clear(); lastTiles = emptyList(); keep(null); continue }
                val frame = grabFrame()
                if (shownSig != null) {
                    // a blur is on the screen: keep it while the rest of the screen stays the same
                    if (frame == null) continue
                    val sig = signature(frame, shownParts)
                    val moved = diff(sig, shownSig!!) > CHANGE_LIMIT
                    frame.recycle()
                    if (!moved) continue
                    clearBlur(); streak.clear(); lastTiles = emptyList(); keep(null)
                    continue
                }
                if (frame == null && lastTiles.isEmpty()) continue
                val tiles = if (frame == null) lastTiles else {
                    val black = isBlack(frame)
                    blackFrames = if (black) blackFrames + 1 else 0
                    _secureScreen.value = blackFrames >= 3
                    if (black) { frame.recycle(); streak.clear(); lastTiles = emptyList(); keep(null); continue }
                    val t = try { container.mediaAnalyzer.analyzeScreenTiles(frame) } catch (e: Exception) { emptyList() }
                    keep(frame)
                    t
                }
                lastTiles = tiles
                _lastCheckAt.value = System.currentTimeMillis()
                val whole = tiles.firstOrNull()
                val parts = tiles.drop(1)
                // the whole screen flagged but no single part: blur every part
                val flagged = parts.filter { it.second.level != ProtectionLevel.ALLOW }
                    .ifEmpty { if (whole != null && whole.second.level != ProtectionLevel.ALLOW) parts.map { it.first to whole.second } else emptyList() }
                val flaggedTiles = flagged.map { it.first }.toSet()
                streak.keys.retainAll(flaggedTiles)
                for (t in flaggedTiles) streak[t] = (streak[t] ?: 0) + 1
                val confirmed = flagged.filter { (t, d) -> d.level == ProtectionLevel.BLOCK || (streak[t] ?: 0) >= 2 }
                val f = held
                if (confirmed.isEmpty() || f == null) continue
                val level = if (confirmed.any { it.second.level == ProtectionLevel.BLOCK }) ProtectionLevel.BLOCK else ProtectionLevel.BLUR
                val strengthOf = confirmed.groupBy { it.first.y }.mapValues { (_, l) -> l.mapNotNull { BlurStrength.of(it.second) }.maxOrNull() ?: BlurStrength.MEDIUM }
                if (!Settings.canDrawOverlays(this@ScreenGuardService)) {
                    _lastError.value = "Found content to blur, but “Display over other apps” is off for 17π, so nothing could be blurred. Turn it on in permission settings."
                    streak.clear(); continue
                }
                _lastError.value = null
                container.stats.record(EventSource.SCREEN, level)
                // whole rows of the screen: a photo in a feed is usually as wide as the screen, so blurring only the
                // flagged tile would leave the other half of the picture visible. Rows next to each other become one part.
                val rects = confirmed.map { it.first.y to it.first.y + it.first.height }.distinct().sortedBy { it.first }
                    .fold(mutableListOf<Pair<Int, Int>>()) { acc, r -> if (acc.isNotEmpty() && acc.last().second >= r.first) acc[acc.size - 1] = acc.last().first to maxOf(acc.last().second, r.second) else acc += r; acc }
                    .map { (top, bottom) -> Rect(0, top, f.width, bottom) to (strengthOf.filterKeys { it in top until bottom }.values.maxOrNull() ?: BlurStrength.MEDIUM) }
                withContext(Dispatchers.Main) { blur.show(rects, f) }
                // explicit content with sound playing is most likely a video: pause it (the owner's rule: porn videos must
                // not play). Sends the standard "pause" media key, which needs no permission; normal media is not touched.
                if (rects.any { it.second == BlurStrength.HIGH }) pauseMediaIfPlaying()
                shownParts = rects.map { it.first }
                shownSig = signature(f, shownParts)
                keep(null); lastTiles = emptyList()
            }
        }
    }

    private fun pauseMediaIfPlaying() {
        val am = getSystemService(android.media.AudioManager::class.java)
        if (!am.isMusicActive) return
        for (a in listOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP))
            am.dispatchMediaKeyEvent(android.view.KeyEvent(a, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE))
    }

    /** A rough grey-level picture (16 × 28) of the screen outside [skip], to notice scrolling or a new page. */
    private fun signature(b: Bitmap, skip: List<Rect>): IntArray {
        val gx = 16; val gy = 28; val out = IntArray(gx * gy) { -1 }
        for (j in 0 until gy) for (i in 0 until gx) {
            val x = (i * b.width + b.width / 2) / gx; val y = (j * b.height + b.height / 2) / gy
            if (skip.any { it.contains(x, y) }) continue
            val c = b.getPixel(x, y)
            out[j * gx + i] = (((c shr 16) and 0xff) * 3 + ((c shr 8) and 0xff) * 6 + (c and 0xff)) / 10
        }
        return out
    }

    /** Mean difference of two signatures over the points both have. */
    private fun diff(a: IntArray, b: IntArray): Int {
        var sum = 0; var n = 0
        for (k in a.indices) if (a[k] >= 0 && b[k] >= 0) { sum += kotlin.math.abs(a[k] - b[k]); n++ }
        return if (n == 0) 0 else sum / n
    }

    /** A frame that is (almost) all black: a secure window, or nothing shared. It is not analysed. */
    private fun isBlack(b: Bitmap): Boolean {
        var bright = 0
        val stepX = (b.width / 12).coerceAtLeast(1); val stepY = (b.height / 20).coerceAtLeast(1)
        var y = stepY / 2
        while (y < b.height) {
            var x = stepX / 2
            while (x < b.width) { val c = b.getPixel(x, y); if (((c shr 16) and 0xff) + ((c shr 8) and 0xff) + (c and 0xff) > 45) bright++; x += stepX }
            y += stepY
        }
        return bright < 3
    }

    private fun grabFrame(): Bitmap? = synchronized(captureLock) {
        val ir = reader ?: return null
        val image = try { ir.acquireLatestImage() } catch (e: Exception) { null } ?: return null
        try {
            val plane = image.planes[0]
            val pixelStride = plane.pixelStride
            val rowPadding = plane.rowStride - pixelStride * image.width
            val padded = Bitmap.createBitmap(image.width + rowPadding / pixelStride, image.height, Bitmap.Config.ARGB_8888)
            padded.copyPixelsFromBuffer(plane.buffer)
            if (rowPadding == 0) padded
            else Bitmap.createBitmap(padded, 0, 0, image.width, image.height).also { padded.recycle() }
        } catch (e: Exception) {
            Log.w(TAG, "frame conversion failed", e)
            null
        } finally {
            image.close()
        }
    }

    /**
     * Rotation / display-size change: resize the virtual display and swap in a reader with the
     * new aspect ratio, so frames are not squashed or cropped after the phone is turned.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val vd = display ?: return
        val (w, h, dpi) = captureSize()
        synchronized(captureLock) {
            val old = reader
            if (old != null && old.width == w && old.height == h) return
            val ir = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
            vd.resize(w, h, dpi)
            vd.surface = ir.surface
            reader = ir
            old?.close()
        }
    }

    override fun onDestroy() {
        scope?.cancel()
        blur.hide()
        display?.release()
        synchronized(captureLock) {
            reader?.close()
            reader = null
        }
        projection?.stop()
        projection = null
        _isRunning.value = false
        _lastCheckAt.value = 0L
        _secureScreen.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "17pi.Screen"
        private const val ACTION_STOP = "com.seventeenpi.screen.STOP"
        private const val ACTION_PAUSE = "com.seventeenpi.screen.PAUSE"
        /** Mean grey-level change (0-255) outside the blur that counts as a new screen. */
        private const val CHANGE_LIMIT = 10
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_DATA = "data"
        private const val CAPTURE_WIDTH = 360
        private const val SAMPLE_INTERVAL_MS = 1_000L
        private const val MISTAKE_PAUSE_MS = 60_000L

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning
        private val _lastError = MutableStateFlow<String?>(null)
        val lastError: StateFlow<String?> = _lastError
        /** When the screen was last checked (0: not yet), so the app can show that Screen Guard is really working. */
        private val _lastCheckAt = MutableStateFlow(0L)
        val lastCheckAt: StateFlow<Long> = _lastCheckAt
        /** The captured screen has been black for a few seconds: a secure window, or Android shares nothing. */
        private val _secureScreen = MutableStateFlow(false)
        val secureScreen: StateFlow<Boolean> = _secureScreen

        /** Opens Android's consent dialog. Screen Guard starts only if the user accepts. */
        fun requestStart(context: Context) {
            context.startActivity(Intent(context, ScreenConsentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        internal fun start(context: Context, resultCode: Int, data: Intent) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, ScreenGuardService::class.java)
                    .putExtra(EXTRA_RESULT_CODE, resultCode)
                    .putExtra(EXTRA_DATA, data),
            )
        }

        internal fun reportConsentDenied() {
            _lastError.value = "Screen analysis was not allowed. Screen Guard is off."
        }

        fun stop(context: Context) {
            if (!_isRunning.value) return
            context.startService(Intent(context, ScreenGuardService::class.java).setAction(ACTION_STOP))
        }
    }
}
