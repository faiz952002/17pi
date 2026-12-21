package com.seventeenpi.feature.protection.screen

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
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
import com.seventeenpi.engine.LiveFrameSmoother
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
 * content is confirmed across frames, a protective shield is drawn over the screen.
 *
 * Honest limits (also shown in the app):
 *  - Apps that mark their windows secure (FLAG_SECURE: many banking, streaming and
 *    private-mode browser windows) appear black and cannot be analysed.
 *  - Detection takes ~1–3 s, so a frame can be briefly visible before the shield appears.
 *  - Rotation is handled by resizing the capture surface.
 *  - Android may end the session (e.g. screen lock on some versions); it must then be restarted.
 */
class ScreenGuardService : Service() {

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private val captureLock = Any()
    private var scope: CoroutineScope? = null
    // About 3 seconds of consistent detection (3 of the last 4 one-second frames) before covering.
    private val smoother = LiveFrameSmoother(windowSize = 4, framesToEscalate = 3)
    /** After "This is a mistake": no analysis until this time. */
    @Volatile private var pausedUntil = 0L
    private lateinit var overlay: ShieldOverlay

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        overlay = ShieldOverlay(this, onDismissed = { smoother.reset() }, onMistake = {
            smoother.reset()
            pausedUntil = System.currentTimeMillis() + MISTAKE_PAUSE_MS
            container.appScope.launch { container.settings.addFalseAlarm() }
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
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
            Notifications.protection(this, getString(R.string.notif_screen_title), getString(R.string.notif_screen_text), stop),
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
            while (isActive) {
                delay(SAMPLE_INTERVAL_MS)
                if (!power.isInteractive || overlay.isShowing || System.currentTimeMillis() < pausedUntil) continue
                val frame = grabFrame() ?: continue
                val decision = try {
                    container.mediaAnalyzer.analyzeScreen(frame)
                } finally {
                    frame.recycle() // the frame is never stored
                } ?: continue

                val before = smoother.current
                val level = smoother.push(decision.level)
                if (level != ProtectionLevel.ALLOW && level != before) {
                    container.stats.record(EventSource.SCREEN, level)
                    if (Settings.canDrawOverlays(this@ScreenGuardService)) {
                        val preview = if (level == ProtectionLevel.BLUR) grabFrame() else null
                        withContext(Dispatchers.Main) { overlay.show(level, preview) }
                    }
                }
            }
        }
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
        smoother.reset()
    }

    override fun onDestroy() {
        scope?.cancel()
        overlay.hide()
        display?.release()
        synchronized(captureLock) {
            reader?.close()
            reader = null
        }
        projection?.stop()
        projection = null
        _isRunning.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "17pi.Screen"
        private const val ACTION_STOP = "com.seventeenpi.screen.STOP"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_DATA = "data"
        private const val CAPTURE_WIDTH = 360
        private const val SAMPLE_INTERVAL_MS = 1_000L
        private const val MISTAKE_PAUSE_MS = 60_000L

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning
        private val _lastError = MutableStateFlow<String?>(null)
        val lastError: StateFlow<String?> = _lastError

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
