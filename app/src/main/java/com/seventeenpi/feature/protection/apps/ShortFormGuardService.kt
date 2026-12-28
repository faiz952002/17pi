package com.seventeenpi.feature.protection.apps

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.seventeenpi.container
import com.seventeenpi.engine.ShortForm
import com.seventeenpi.engine.ShortFormBlocker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Shorts/Reels blocker. Android lets this run only after the person turns it on in Accessibility settings, and its
 * config limits it to YouTube and Instagram. It reads only view ids (ShortForm.viewIds) and presses Back when the
 * short-video player is open. No text, pictures or history are read, stored or sent.
 */
class ShortFormGuardService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val blocker = ShortFormBlocker()
    @Volatile private var enabled: Set<ShortForm> = emptySet()
    private var lastLookAt = 0L

    override fun onServiceConnected() {
        connected.value = true
        scope.launch {
            container.settings.settings.collect { s ->
                enabled = buildSet {
                    if (s.blockShorts) add(ShortForm.YOUTUBE_SHORTS)
                    if (s.blockReels) add(ShortForm.INSTAGRAM_REELS)
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        if (enabled.isEmpty()) return
        val pkg = e.packageName?.toString() ?: return
        val form = ShortForm.forPackage(pkg) ?: return
        if (form !in enabled) return
        val now = SystemClock.elapsedRealtime()
        // content changes come many times a second while scrolling: look at most every 400 ms
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && now - lastLookAt < 400) return
        lastLookAt = now
        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return
        val visible = form.fullIds.filter { id ->
            runCatching { root.findAccessibilityNodeInfosByViewId(id).any { it.isVisibleToUser } }.getOrDefault(false)
        }
        val blocked = blocker.check(pkg, visible, enabled, now) ?: return
        performGlobalAction(GLOBAL_ACTION_BACK)
        Toast.makeText(this, "17π: ${blocked.label} blocked", Toast.LENGTH_SHORT).show()
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        connected.value = false
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private val connected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = connected

        /** Whether the person has turned this service on in Android's Accessibility settings. */
        fun isEnabled(ctx: Context): Boolean {
            val me = ComponentName(ctx, ShortFormGuardService::class.java)
            val list = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return list.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
