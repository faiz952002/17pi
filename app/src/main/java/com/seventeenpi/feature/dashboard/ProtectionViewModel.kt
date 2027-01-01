package com.seventeenpi.feature.dashboard

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seventeenpi.container
import com.seventeenpi.core.ai.ModelStatus
import com.seventeenpi.core.common.DeviceInfo
import com.seventeenpi.core.common.DeviceStatus
import com.seventeenpi.core.permissions.PermissionState
import com.seventeenpi.data.repositories.AppSettings
import com.seventeenpi.data.repositories.ProtectionTotals
import com.seventeenpi.data.repositories.Sensitivity
import com.seventeenpi.data.repositories.UpstreamDns
import com.seventeenpi.engine.DomainMatcher
import com.seventeenpi.feature.protection.screen.ScreenGuardService
import com.seventeenpi.feature.protection.vpn.FilterVpnService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProtectionUiState(
    val settings: AppSettings = AppSettings(),
    val totals: ProtectionTotals = ProtectionTotals(),
    val today: Int = 0,
    val vpnRunning: Boolean = false,
    val vpnError: String? = null,
    val screenRunning: Boolean = false,
    val screenError: String? = null,
    val lastScanAt: Long? = null,
    val model: ModelStatus = ModelStatus.NotInstalled,
    val permissions: List<PermissionState> = emptyList(),
    val device: DeviceInfo? = null,
    val batteryUnrestricted: Boolean = false,
    val blocklistSize: Int = 0,
    val message: String? = null,
    /** The Shorts/Reels accessibility service is turned on in Android settings. */
    val shortGuardOn: Boolean = false,
) {
    /** A known family filter set as Android Private DNS and active right now (no VPN icon mode). */
    val privateDnsFilter: com.seventeenpi.engine.dns.PrivateDnsProvider?
        get() = if (device?.privateDnsActive == true) com.seventeenpi.engine.dns.PrivateDnsProviders.match(device.privateDnsServer) else null

    /** Protection is "on" only when at least one layer is actually running. */
    val anyProtectionActive: Boolean get() = vpnRunning || screenRunning || privateDnsFilter != null
}

private data class Live(
    val vpn: Boolean, val vpnErr: String?, val screen: Boolean, val screenErr: String?,
)

/**
 * Shared state for the dashboard and protection screens. Every number shown comes
 * from the local database or from live Android state — nothing is simulated.
 */
class ProtectionViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container

    private val polled = MutableStateFlow(Polled())
    private data class Polled(
        val permissions: List<PermissionState> = emptyList(),
        val device: DeviceInfo? = null,
        val battery: Boolean = false,
        val blocklistSize: Int = 0,
        val message: String? = null,
        val shortGuardOn: Boolean = false,
    )

    private val live = combine(
        FilterVpnService.isRunning, FilterVpnService.lastError,
        ScreenGuardService.isRunning, ScreenGuardService.lastError,
    ) { a, b, d, e -> Live(a, b, d, e) }

    val state: StateFlow<ProtectionUiState> = combine(
        c.settings.settings, c.stats.totals, c.stats.todayCount(), c.media.lastScanAt,
        combine(live, polled) { l, p -> l to p },
    ) { settings, totals, today, lastScan, (l, p) ->
        ProtectionUiState(
            settings = settings,
            totals = totals,
            today = today,
            vpnRunning = l.vpn,
            vpnError = l.vpnErr,
            screenRunning = l.screen,
            screenError = l.screenErr,
            lastScanAt = lastScan,
            model = c.classifier.status,
            permissions = p.permissions,
            device = p.device,
            batteryUnrestricted = p.battery,
            blocklistSize = p.blocklistSize,
            message = p.message,
            shortGuardOn = p.shortGuardOn,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProtectionUiState())

    /** Re-reads Android state that has no change callback (call on resume). */
    fun refresh() {
        viewModelScope.launch {
            val settings = c.settings.current()
            val size = runCatching { c.blocklist.buildMatcher(settings).blockedCount }.getOrDefault(0)
            polled.value = polled.value.copy(
                permissions = c.permissions.snapshot(),
                device = DeviceStatus.read(getApplication(), FilterVpnService.isRunning.value),
                battery = c.permissions.ignoringBatteryOptimizations(),
                blocklistSize = size,
                shortGuardOn = com.seventeenpi.feature.protection.apps.ShortFormGuardService.isEnabled(getApplication()),
            )
        }
    }

    fun consumeMessage() { polled.value = polled.value.copy(message = null) }
    private fun say(msg: String) { polled.value = polled.value.copy(message = msg) }

    // --- Website protection ---

    /** Called after Android's VPN consent dialog was accepted (or was not needed). */
    fun enableWebsiteProtection() {
        viewModelScope.launch {
            c.settings.setWebsiteProtection(true)
            FilterVpnService.start(getApplication())
        }
    }

    fun disableWebsiteProtection() {
        viewModelScope.launch {
            c.settings.setWebsiteProtection(false)
            FilterVpnService.stop(getApplication())
            com.seventeenpi.core.buddy.BuddyAlerts.send(getApplication(), com.seventeenpi.core.buddy.BuddyAlerts.WEBSITE_OFF)
        }
    }

    fun setSafeSearch(on: Boolean) = viewModelScope.launch { c.settings.setSafeSearch(on) }
    fun setBlockShorts(on: Boolean) = viewModelScope.launch { c.settings.setBlockShorts(on) }
    fun setBlockReels(on: Boolean) = viewModelScope.launch { c.settings.setBlockReels(on) }
    fun addKeyword(k: String) = viewModelScope.launch { if (!c.settings.addKeyword(k)) say("Use at least 3 letters or digits.") }
    fun removeKeyword(k: String) = viewModelScope.launch { c.settings.removeKeyword(k) }
    fun setBlockOtherBrowsers(on: Boolean, allowed: String?) = viewModelScope.launch { c.settings.setBlockOtherBrowsers(on, allowed) }
    fun setBlockScreenOn(on: Boolean) = viewModelScope.launch { c.settings.setBlockScreenOn(on) }
    fun setBlockScreenQuote(q: String?) = viewModelScope.launch { c.settings.setBlockScreenQuote(q) }
    /** Copies the picked photo into 17π's private storage (made smaller); only on this phone. */
    fun setBlockScreenPhoto(uri: android.net.Uri?) = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
        val ctx = getApplication<Application>()
        val file = com.seventeenpi.feature.protection.apps.BlockScreenActivity.imageFile(ctx)
        if (uri == null) { file.delete(); say("Photo removed."); return@launch }
        val ok = runCatching {
            val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while (maxOf(opts.outWidth, opts.outHeight) / sample > 1600) sample *= 2
            val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: error("unreadable")
            file.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it) }
        }.isSuccess
        say(if (ok) "Photo set for the block screen." else "Could not use that photo.")
    }
    fun setAppBlocked(pkg: String, on: Boolean) = viewModelScope.launch { c.settings.setAppBlocked(pkg, on) }
    fun setAppLimit(pkg: String, minutes: Int?) = viewModelScope.launch { c.settings.setAppLimit(pkg, minutes) }
    fun saveSchedule(s: com.seventeenpi.engine.BlockSchedule) = viewModelScope.launch { c.settings.saveSchedule(s) }
    fun deleteSchedule(id: Long) = viewModelScope.launch { c.settings.deleteSchedule(id) }
    fun setYouTubeRestricted(on: Boolean) = viewModelScope.launch { c.settings.setYouTubeRestricted(on) }
    fun setUpstream(u: UpstreamDns) = viewModelScope.launch { c.settings.setUpstream(u) }
    fun setSensitivity(s: Sensitivity) = viewModelScope.launch { c.settings.setSensitivity(s) }

    fun addBlocked(raw: String) = viewModelScope.launch {
        val d = DomainMatcher.normalize(raw.removePrefix("https://").removePrefix("http://").substringBefore('/'))
        if (d == null || '.' !in d) say("That doesn't look like a website address.") else { c.settings.addBlocked(d); say("$d will be blocked."); refresh() }
    }
    fun removeBlocked(d: String) = viewModelScope.launch { c.settings.removeBlocked(d); refresh() }
    fun addAllowed(raw: String) = viewModelScope.launch {
        val d = DomainMatcher.normalize(raw.removePrefix("https://").removePrefix("http://").substringBefore('/'))
        if (d == null || '.' !in d) say("That doesn't look like a website address.") else { c.settings.addAllowed(d); say("$d will always be allowed."); refresh() }
    }
    fun removeAllowed(d: String) = viewModelScope.launch { c.settings.removeAllowed(d); refresh() }

    fun importList(uri: Uri) = viewModelScope.launch {
        runCatching { c.blocklist.importFrom(uri) }
            .onSuccess { say("Imported $it domains."); restartVpnIfRunning() }
            .onFailure { say(it.message ?: "Could not import that file.") }
        refresh()
    }

    fun clearImported() = viewModelScope.launch { c.blocklist.clearImported(); restartVpnIfRunning(); refresh() }

    private fun restartVpnIfRunning() {
        if (FilterVpnService.isRunning.value) {
            FilterVpnService.stop(getApplication())
            viewModelScope.launch {
                kotlinx.coroutines.delay(600)
                FilterVpnService.start(getApplication())
            }
        }
    }

    // --- Screen Guard ---
    fun startScreenGuard() = ScreenGuardService.requestStart(getApplication())
    /** Under the porn-protection lock Screen Guard has no ordinary OFF (see [unlock]). */
    fun stopScreenGuard() = viewModelScope.launch {
        if (c.settings.current().pornLock) say("Porn protection is locked. Use “Request unlock” to turn it off after the wait.")
        else {
            ScreenGuardService.stop(getApplication())
            com.seventeenpi.core.buddy.BuddyAlerts.send(getApplication(), com.seventeenpi.core.buddy.BuddyAlerts.SCREEN_OFF)
        }
    }

    // --- Porn-protection lock (engine ProtectionLock) ---
    fun lockPornProtection(waitDays: Int = 1) = viewModelScope.launch { c.settings.lockPornProtection(waitDays); say("Porn protection is locked. Unlock wait: ${com.seventeenpi.engine.ProtectionLock.label(waitDays)}.") }
    fun setLockWait(days: Int) = viewModelScope.launch {
        say(if (c.settings.setLockWait(days)) "Unlock wait is now ${com.seventeenpi.engine.ProtectionLock.label(days)}." else "While locked, the wait can only be made longer.")
    }
    fun requestUnlock() = viewModelScope.launch {
        if (c.settings.current().lockReleaseRequestedAt == 0L) com.seventeenpi.core.buddy.BuddyAlerts.send(getApplication(), com.seventeenpi.core.buddy.BuddyAlerts.UNLOCK_REQUESTED)
        c.settings.requestLockRelease(); say("Unlock requested. It can be turned off after ${com.seventeenpi.engine.ProtectionLock.label(c.settings.current().lockWaitDays)}; you can cancel before.") }
    fun cancelUnlock() = viewModelScope.launch { c.settings.cancelLockRelease(); say("Unlock request cancelled. Protection stays locked.") }
    fun unlock() = viewModelScope.launch {
        val ok = c.settings.unlockPornProtection()
        if (ok) com.seventeenpi.core.buddy.BuddyAlerts.send(getApplication(), com.seventeenpi.core.buddy.BuddyAlerts.LOCK_OFF)
        say(if (ok) "The lock is off. You can turn protections off again." else "The wait is not over yet.")
    }

    // --- Privacy ---
    fun deleteAllData() = viewModelScope.launch {
        val locked = c.settings.current().pornLock
        FilterVpnService.stop(getApplication())
        if (!locked) ScreenGuardService.stop(getApplication())   // the lock keeps Screen Guard running
        c.stats.clear()
        c.media.clear()
        c.growth.clear()
        c.life.clear()
        c.learn.clear()
        c.blocklist.clearImported()
        c.settings.resetProtectionSettings()
        c.crypto.destroyKey()
        say("All 17π data on this device was deleted.")
        refresh()
    }

    fun clearStatistics() = viewModelScope.launch { c.stats.clear(); say("Statistics cleared.") }

    fun completeOnboarding() = viewModelScope.launch { c.settings.setOnboardingDone() }
}
