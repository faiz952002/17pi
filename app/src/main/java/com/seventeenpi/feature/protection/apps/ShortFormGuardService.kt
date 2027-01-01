package com.seventeenpi.feature.protection.apps

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.seventeenpi.container
import com.seventeenpi.engine.ActiveBlocks
import com.seventeenpi.engine.AppBlockRules
import com.seventeenpi.engine.BlockSchedule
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
 * App and Shorts/Reels blocker. Android lets this run only after the person turns it on in Accessibility settings.
 * For apps the person blocked it uses only the package name of the window that opened (→ home screen). In YouTube
 * and Instagram it reads only view ids (ShortForm.viewIds) and presses Back when the short-video player is open.
 * No text, pictures or history are read, stored or sent.
 */
class ShortFormGuardService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val blocker = ShortFormBlocker()
    @Volatile private var always: Set<ShortForm> = emptySet()
    @Volatile private var schedules: List<BlockSchedule> = emptyList()
    @Volatile private var blockedApps: Set<String> = emptySet()
    @Volatile private var chosenApps: Set<String> = emptySet()
    @Volatile private var otherBrowsers: Boolean = false
    @Volatile private var blockScreenOn: Boolean = true
    @Volatile private var allowedBrowser: String? = null
    @Volatile private var limits: Map<String, Int> = emptyMap()
    private val usedCache = HashMap<String, Pair<Long, Long>>()   // pkg → (used ms today, when read, elapsed clock)
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var front: String? = null
    private var browsersAt = Long.MIN_VALUE / 2
    private var launcher: String? = null
    private var lastLookAt = 0L
    private var lastHomeAt = Long.MIN_VALUE / 2
    private val study = com.seventeenpi.engine.YouTubeStudy.Gate()

    override fun onServiceConnected() {
        connected.value = true
        launcher = runCatching {
            packageManager.resolveActivity(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
        }.getOrNull()
        scope.launch {
            container.settings.settings.collect { s ->
                always = buildSet {
                    if (s.blockShorts) add(ShortForm.YOUTUBE_SHORTS)
                    if (s.blockReels) add(ShortForm.INSTAGRAM_REELS)
                }
                schedules = s.schedules
                chosenApps = s.blockedApps
                otherBrowsers = s.blockOtherBrowsers
                blockScreenOn = s.blockScreenOn
                allowedBrowser = s.allowedBrowser
                limits = s.appLimits
                browsersAt = Long.MIN_VALUE / 2
                refreshBlockedApps(SystemClock.elapsedRealtime())
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        val pkg = e.packageName?.toString() ?: return
        val now = SystemClock.elapsedRealtime()
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) refreshBlockedApps(now)
        // focus mode (Pomodoro / SOS): chosen distracting apps, until it ends by itself
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val f = com.seventeenpi.core.common.FocusMode.load(this)
            if (com.seventeenpi.engine.FocusRules.isBlocked(pkg, f.untilMs, System.currentTimeMillis(), f.paused, packageName, launcher)) {
                val left = com.seventeenpi.engine.FocusRules.minutesLeft(f.untilMs, System.currentTimeMillis())
                goHome(now, appLabel(pkg), " is paused for ${f.reason.ifBlank { "focus" }} · $left min left")
                return
            }
        }
        // daily limits: time used today from Android's usage records; at the limit the app goes home until midnight
        val cls = e.className?.toString().orEmpty()
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg != packageName && pkg != "com.android.systemui" && !cls.startsWith("android.inputmethodservice")) {
            front = pkg
            handler.removeCallbacksAndMessages(LIMIT_TOKEN)
            val limit = limits[pkg]
            if (limit != null && com.seventeenpi.engine.AppLimits.canLimit(pkg, packageName, launcher)) {
                val used = usedToday(pkg, now)
                if (com.seventeenpi.engine.AppLimits.isOver(used, limit)) { goHome(now, appLabel(pkg), " has used its $limit min for today"); return }
                // check again when the minutes run out while it stays open
                handler.postAtTime({ if (front == pkg) { usedCache.remove(pkg); onLimitTimer(pkg) } }, LIMIT_TOKEN,
                    SystemClock.uptimeMillis() + com.seventeenpi.engine.AppLimits.leftMs(used, limit) + 2_000)
            }
        }
        // apps the person blocked: only the package name of the window that opened is used
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && AppBlockRules.isBlocked(pkg, blockedApps, packageName, launcher)) {
            goHome(now, appLabel(pkg), " is blocked")
            return
        }
        // YouTube study mode: YouTube opens only through 17π's study search; Shorts stay blocked
        val studyOn = com.seventeenpi.core.common.StudyMode.isOn(this)
        if (studyOn && e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val ignore = pkg == "com.android.systemui" || pkg == "com.google.android.gms" || cls.startsWith("android.inputmethodservice") || cls.contains("Toast")
            val d = study.onWindow(pkg, System.currentTimeMillis(), com.seventeenpi.core.common.StudyMode.passUntil(this), ignore)
            if (d == com.seventeenpi.engine.YouTubeStudy.Decision.SEND_TO_STUDY && now - lastHomeAt >= 1_500) {
                lastHomeAt = now
                performGlobalAction(GLOBAL_ACTION_HOME)
                StudySearchActivity.show(this)
                return
            }
        }
        if (ShortForm.forPackage(pkg) == null) return
        if (!studyOn && always.isEmpty() && schedules.none { it.enabled && it.blocksSomething }) return
        val local = java.time.LocalTime.now()
        val active = ActiveBlocks.at(java.time.LocalDate.now().dayOfWeek.value, local.hour * 60 + local.minute, always, schedules)
        if (pkg in active.apps) {
            // a whole app is blocked by a schedule: go to the home screen
            val until = active.untilMin?.let { " is blocked till ${BlockSchedule.hhmm(it)}" } ?: " is blocked today"
            goHome(now, ShortForm.forPackage(pkg)?.label?.substringBefore(' ') ?: appLabel(pkg), until)
            return
        }
        val enabled = if (studyOn) active.shortForms + ShortForm.YOUTUBE_SHORTS else active.shortForms
        val form = ShortForm.forPackage(pkg) ?: return
        if (form !in enabled) return
        // content changes come many times a second while scrolling: look at most every 400 ms
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && now - lastLookAt < 400) return
        lastLookAt = now
        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return
        val visible = form.fullIds.filter { id ->
            runCatching { root.findAccessibilityNodeInfosByViewId(id).any { it.isVisibleToUser } }.getOrDefault(false)
        }
        val blocked = blocker.check(pkg, visible, enabled, now) ?: return
        performGlobalAction(GLOBAL_ACTION_BACK)
        com.seventeenpi.core.buddy.BuddyAlerts.blockedTry(this)
        Toast.makeText(this, com.seventeenpi.ui.i18n.tr("17π: ${blocked.label} blocked"), Toast.LENGTH_SHORT).show()
    }

    private fun usedToday(pkg: String, now: Long): Long {
        usedCache[pkg]?.let { (ms, at) -> if (now - at < 45_000) return ms + (now - at) }
        val ms = runCatching { com.seventeenpi.core.common.ScreenTime.day(this, 0).firstOrNull { it.pkg == pkg }?.ms ?: 0L }.getOrDefault(0L)
        usedCache[pkg] = ms to now
        return ms
    }

    private fun onLimitTimer(pkg: String) {
        val limit = limits[pkg] ?: return
        val now = SystemClock.elapsedRealtime()
        val used = usedToday(pkg, now)
        if (com.seventeenpi.engine.AppLimits.isOver(used, limit)) goHome(now, appLabel(pkg), " has used its $limit min for today")
        else handler.postAtTime({ if (front == pkg) { usedCache.remove(pkg); onLimitTimer(pkg) } }, LIMIT_TOKEN,
            SystemClock.uptimeMillis() + com.seventeenpi.engine.AppLimits.leftMs(used, limit) + 2_000)
    }

    /** Chosen apps plus, if on, every browser except the allowed one (browser list re-read every 10 minutes). */
    private fun refreshBlockedApps(now: Long) {
        if (!otherBrowsers) { blockedApps = chosenApps; return }
        if (now - browsersAt < 600_000) return
        browsersAt = now
        val browsers = Browsers.installed(this).keys
        blockedApps = chosenApps + AppBlockRules.otherBrowsers(browsers, allowedBrowser, packageName, launcher)
    }

    private fun goHome(now: Long, name: String, what: String) {
        if (now - lastHomeAt < 1_500) return
        lastHomeAt = now
        performGlobalAction(GLOBAL_ACTION_HOME)
        com.seventeenpi.core.buddy.BuddyAlerts.blockedTry(this)
        if (blockScreenOn) BlockScreenActivity.show(this, "$name$what")
        else Toast.makeText(this, "17π: $name$what", Toast.LENGTH_SHORT).show()
    }

    private fun appLabel(pkg: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault("This app")

    override fun onInterrupt() {}

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        // the person turned the service off in Accessibility settings while something was being blocked
        if (always.isNotEmpty() || blockedApps.isNotEmpty() || schedules.any { it.enabled && it.blocksSomething })
            com.seventeenpi.core.buddy.BuddyAlerts.send(this, com.seventeenpi.core.buddy.BuddyAlerts.BLOCKER_OFF)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        connected.value = false
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private val connected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = connected

        /** Whether the person has turned this service on in Android's Accessibility settings. */
        private val LIMIT_TOKEN = Any()

        fun isEnabled(ctx: Context): Boolean {
            val me = ComponentName(ctx, ShortFormGuardService::class.java)
            val list = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return list.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
