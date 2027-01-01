package com.seventeenpi.data.repositories

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.seventeenpi.engine.ThresholdConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

enum class Sensitivity(val thresholds: ThresholdConfig, val label: String) {
    STANDARD(ThresholdConfig(blockExplicit = 0.80f, blurExplicit = 0.45f, blurSuggestive = 0.70f), "Standard"),
    STRICT(ThresholdConfig(blockExplicit = 0.65f, blurExplicit = 0.30f, blurSuggestive = 0.55f), "Strict"),
}

enum class UpstreamDns(val label: String, val servers: List<String>) {
    FAMILY("Cloudflare for Families (adds a second adult-content filter)", listOf("1.1.1.3", "1.0.0.3")),
    STANDARD("Cloudflare (no extra filtering)", listOf("1.1.1.1", "1.0.0.1")),
}

data class AppSettings(
    val onboardingDone: Boolean = false,
    val websiteProtection: Boolean = false,
    val safeSearch: Boolean = true,
    val youtubeRestricted: Boolean = true,
    val autoUpdateCheck: Boolean = true,
    val lastNotifiedUpdate: Int = 0,
    /** How often the user said a Screen Guard cover was wrong (a number only). */
    val falseAlarms: Int = 0,
    /** Subscription (Dec 2026): trial start, server-confirmed paid-until, latest time seen. 0 = not set. */
    val trialStartedAt: Long = 0,
    val paidUntil: Long = 0,
    val maxSeenAt: Long = 0,
    val sensitivity: Sensitivity = Sensitivity.STANDARD,
    val upstream: UpstreamDns = UpstreamDns.FAMILY,
    val customBlocked: Set<String> = emptySet(),
    val customAllowed: Set<String> = emptySet(),
    /** The porn-protection lock (engine ProtectionLock): on only after the person's explicit consent. */
    val pornLock: Boolean = false,
    val lockReleaseRequestedAt: Long = 0,
    val lockWaitDays: Int = 1,
    /** Short-video blocking (needs the 17π accessibility service, which the person turns on). */
    val blockShorts: Boolean = false,
    val blockReels: Boolean = false,
    /** Time blocking schedules (engine BlockSchedule). */
    val schedules: List<com.seventeenpi.engine.BlockSchedule> = emptyList(),
    /** Custom blocklist: keywords in website names, and apps (package names) the person chose. */
    val blockedKeywords: Set<String> = emptySet(),
    val blockedApps: Set<String> = emptySet(),
    /** Daily minutes per app (engine AppLimits). */
    val appLimits: Map<String, Int> = emptyMap(),
    /** Block every browser except [allowedBrowser]. */
    val blockOtherBrowsers: Boolean = false,
    val allowedBrowser: String? = null,
    /** Block screen: shown when a blocked app opens; the person's own line (null = 17π's lines). */
    val blockScreenOn: Boolean = true,
    val blockScreenQuote: String? = null,
) {
    val lock: com.seventeenpi.engine.ProtectionLock get() = com.seventeenpi.engine.ProtectionLock(pornLock, lockReleaseRequestedAt, lockWaitDays)
}

/**
 * Non-sensitive app preferences (feature switches). Sensitive records live in the
 * Room database with Keystore encryption; nothing here identifies content or sites
 * the user visited — custom domains are ones the user typed themselves.
 */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val onboarding = booleanPreferencesKey("onboarding_done")
        val website = booleanPreferencesKey("website_protection")
        val safeSearch = booleanPreferencesKey("safe_search")
        val youtube = booleanPreferencesKey("youtube_restricted")
        val autoUpdate = booleanPreferencesKey("auto_update_check")
        val notifiedUpdate = androidx.datastore.preferences.core.intPreferencesKey("last_notified_update")
        val falseAlarms = androidx.datastore.preferences.core.intPreferencesKey("screen_false_alarms")
        val trialStart = androidx.datastore.preferences.core.longPreferencesKey("trial_started_at")
        val paidUntil = androidx.datastore.preferences.core.longPreferencesKey("paid_until")
        val maxSeen = androidx.datastore.preferences.core.longPreferencesKey("max_seen_at")
        val sensitivity = stringPreferencesKey("sensitivity")
        val upstream = stringPreferencesKey("upstream_dns")
        val blocked = stringSetPreferencesKey("custom_blocked")
        val allowed = stringSetPreferencesKey("custom_allowed")
        val pornLock = booleanPreferencesKey("porn_lock")
        val lockRelease = androidx.datastore.preferences.core.longPreferencesKey("porn_lock_release_requested_at")
        val lockWait = androidx.datastore.preferences.core.intPreferencesKey("porn_lock_wait_days")
        val blockShorts = booleanPreferencesKey("block_youtube_shorts")
        val blockReels = booleanPreferencesKey("block_instagram_reels")
        val schedules = stringPreferencesKey("block_schedules")
        val appLimits = stringPreferencesKey("app_limits")
        val keywords = stringSetPreferencesKey("blocked_keywords")
        val apps = stringSetPreferencesKey("blocked_apps")
        val otherBrowsers = booleanPreferencesKey("block_other_browsers")
        val allowedBrowser = stringPreferencesKey("allowed_browser")
        val blockScreenOn = booleanPreferencesKey("block_screen_on")
        val blockScreenQuote = stringPreferencesKey("block_screen_quote")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    private fun Preferences.toSettings() = AppSettings(
        onboardingDone = this[Keys.onboarding] ?: false,
        websiteProtection = this[Keys.website] ?: false,
        safeSearch = this[Keys.safeSearch] ?: true,
        youtubeRestricted = this[Keys.youtube] ?: true,
        autoUpdateCheck = this[Keys.autoUpdate] ?: true,
        lastNotifiedUpdate = this[Keys.notifiedUpdate] ?: 0,
        falseAlarms = this[Keys.falseAlarms] ?: 0,
        trialStartedAt = this[Keys.trialStart] ?: 0,
        paidUntil = this[Keys.paidUntil] ?: 0,
        maxSeenAt = this[Keys.maxSeen] ?: 0,
        sensitivity = runCatching { Sensitivity.valueOf(this[Keys.sensitivity] ?: "") }.getOrDefault(Sensitivity.STANDARD),
        upstream = runCatching { UpstreamDns.valueOf(this[Keys.upstream] ?: "") }.getOrDefault(UpstreamDns.FAMILY),
        customBlocked = this[Keys.blocked] ?: emptySet(),
        customAllowed = this[Keys.allowed] ?: emptySet(),
        pornLock = this[Keys.pornLock] ?: false,
        lockReleaseRequestedAt = this[Keys.lockRelease] ?: 0,
        lockWaitDays = this[Keys.lockWait] ?: 1,
        blockShorts = this[Keys.blockShorts] ?: false,
        blockReels = this[Keys.blockReels] ?: false,
        schedules = com.seventeenpi.engine.BlockSchedule.decode(this[Keys.schedules]),
        blockedKeywords = this[Keys.keywords] ?: emptySet(),
        blockedApps = this[Keys.apps] ?: emptySet(),
        appLimits = com.seventeenpi.engine.AppLimits.decode(this[Keys.appLimits]),
        blockOtherBrowsers = this[Keys.otherBrowsers] ?: false,
        allowedBrowser = this[Keys.allowedBrowser],
        blockScreenOn = this[Keys.blockScreenOn] ?: true,
        blockScreenQuote = this[Keys.blockScreenQuote],
    )

    /** Turns the lock on (after consent); clears any earlier unlock request. */
    suspend fun lockPornProtection(waitDays: Int = 1) = context.dataStore.edit {
        it[Keys.pornLock] = true; it[Keys.lockRelease] = 0L; it[Keys.lockWait] = com.seventeenpi.engine.ProtectionLock.normalizeDays(waitDays)
    }
    /** Changes the unlock wait; while locked only a longer wait is accepted. Returns false when refused. */
    suspend fun setLockWait(days: Int): Boolean {
        var ok = false
        context.dataStore.edit {
            val l = com.seventeenpi.engine.ProtectionLock(it[Keys.pornLock] ?: false, it[Keys.lockRelease] ?: 0L, it[Keys.lockWait] ?: 1).withWait(days)
            if (l != null) { it[Keys.lockWait] = l.waitDays; ok = true }
        }
        return ok
    }
    /** "Request unlock": the wait starts now (an earlier request keeps its time). */
    suspend fun requestLockRelease(now: Long = System.currentTimeMillis()) = context.dataStore.edit { if ((it[Keys.lockRelease] ?: 0L) == 0L) it[Keys.lockRelease] = now }
    suspend fun cancelLockRelease() = context.dataStore.edit { it[Keys.lockRelease] = 0L }
    /** Turns the lock off; only when [com.seventeenpi.engine.ProtectionLock.mayTurnOff] allows it. */
    suspend fun unlockPornProtection(now: Long = System.currentTimeMillis()): Boolean {
        var ok = false
        context.dataStore.edit {
            val lock = com.seventeenpi.engine.ProtectionLock(it[Keys.pornLock] ?: false, it[Keys.lockRelease] ?: 0L, it[Keys.lockWait] ?: 1)
            if (lock.mayTurnOff(now, it[Keys.maxSeen] ?: 0L)) { it[Keys.pornLock] = false; it[Keys.lockRelease] = 0L; ok = true }
        }
        return ok
    }

    suspend fun setOnboardingDone() = context.dataStore.edit { it[Keys.onboarding] = true }
    suspend fun setWebsiteProtection(on: Boolean) = context.dataStore.edit { it[Keys.website] = on }
    suspend fun setSafeSearch(on: Boolean) = context.dataStore.edit { it[Keys.safeSearch] = on }
    suspend fun setYouTubeRestricted(on: Boolean) = context.dataStore.edit { it[Keys.youtube] = on }
    suspend fun setBlockShorts(on: Boolean) = context.dataStore.edit { it[Keys.blockShorts] = on }
    suspend fun setBlockReels(on: Boolean) = context.dataStore.edit { it[Keys.blockReels] = on }
    suspend fun addKeyword(raw: String): Boolean {
        val k = com.seventeenpi.engine.DomainMatcher.normalizeKeyword(raw) ?: return false
        context.dataStore.edit { it[Keys.keywords] = (it[Keys.keywords] ?: emptySet()) + k }
        return true
    }
    suspend fun removeKeyword(k: String) = context.dataStore.edit { it[Keys.keywords] = (it[Keys.keywords] ?: emptySet()) - k }
    suspend fun setBlockOtherBrowsers(on: Boolean, allowed: String?) = context.dataStore.edit {
        it[Keys.otherBrowsers] = on
        if (allowed != null) it[Keys.allowedBrowser] = allowed
    }
    suspend fun setBlockScreenOn(on: Boolean) = context.dataStore.edit { it[Keys.blockScreenOn] = on }
    suspend fun setBlockScreenQuote(q: String?) = context.dataStore.edit {
        val t = q?.trim()?.take(200)
        if (t.isNullOrEmpty()) it.remove(Keys.blockScreenQuote) else it[Keys.blockScreenQuote] = t
    }
    /** Sets (minutes) or removes (null) the daily limit of one app. */
    suspend fun setAppLimit(pkg: String, minutes: Int?) = context.dataStore.edit {
        val cur = com.seventeenpi.engine.AppLimits.decode(it[Keys.appLimits]).toMutableMap()
        if (minutes == null) cur.remove(pkg) else cur[pkg] = com.seventeenpi.engine.AppLimits.normalize(minutes)
        it[Keys.appLimits] = com.seventeenpi.engine.AppLimits.encode(cur)
    }
    suspend fun setAppBlocked(pkg: String, on: Boolean) = context.dataStore.edit {
        val cur = it[Keys.apps] ?: emptySet()
        it[Keys.apps] = if (on) cur + pkg else cur - pkg
    }

    /** Adds or replaces (same id) a schedule. */
    suspend fun saveSchedule(s: com.seventeenpi.engine.BlockSchedule) = context.dataStore.edit {
        val list = com.seventeenpi.engine.BlockSchedule.decode(it[Keys.schedules]).filter { o -> o.id != s.id } + s
        it[Keys.schedules] = com.seventeenpi.engine.BlockSchedule.encode(list.sortedBy { o -> o.startMin })
    }
    suspend fun deleteSchedule(id: Long) = context.dataStore.edit {
        it[Keys.schedules] = com.seventeenpi.engine.BlockSchedule.encode(com.seventeenpi.engine.BlockSchedule.decode(it[Keys.schedules]).filter { o -> o.id != id })
    }
    suspend fun setAutoUpdateCheck(on: Boolean) = context.dataStore.edit { it[Keys.autoUpdate] = on }
    suspend fun setLastNotifiedUpdate(code: Int) = context.dataStore.edit { it[Keys.notifiedUpdate] = code }
    suspend fun addFalseAlarm() = context.dataStore.edit { it[Keys.falseAlarms] = (it[Keys.falseAlarms] ?: 0) + 1 }

    /** Paid-until time as confirmed by the 17π server (never set from the phone's own guess). */
    suspend fun setPaidUntil(until: Long) = context.dataStore.edit { it[Keys.paidUntil] = until }

    /** Starts the trial on first use and remembers the latest time seen (clock set back does not extend it). */
    suspend fun touchSubscriptionClock(now: Long = System.currentTimeMillis()) = context.dataStore.edit {
        if ((it[Keys.trialStart] ?: 0L) == 0L) it[Keys.trialStart] = now
        if (now > (it[Keys.maxSeen] ?: 0L)) it[Keys.maxSeen] = now
    }
    suspend fun setSensitivity(s: Sensitivity) = context.dataStore.edit { it[Keys.sensitivity] = s.name }
    suspend fun setUpstream(u: UpstreamDns) = context.dataStore.edit { it[Keys.upstream] = u.name }

    suspend fun addBlocked(domain: String) = context.dataStore.edit {
        it[Keys.blocked] = (it[Keys.blocked] ?: emptySet()) + domain
        it[Keys.allowed] = (it[Keys.allowed] ?: emptySet()) - domain
    }
    suspend fun removeBlocked(domain: String) = context.dataStore.edit { it[Keys.blocked] = (it[Keys.blocked] ?: emptySet()) - domain }
    suspend fun addAllowed(domain: String) = context.dataStore.edit {
        it[Keys.allowed] = (it[Keys.allowed] ?: emptySet()) + domain
        it[Keys.blocked] = (it[Keys.blocked] ?: emptySet()) - domain
    }
    suspend fun removeAllowed(domain: String) = context.dataStore.edit { it[Keys.allowed] = (it[Keys.allowed] ?: emptySet()) - domain }

    /** Clears preferences but keeps onboarding complete. */
    suspend fun resetProtectionSettings() = context.dataStore.edit {
        val done = it[Keys.onboarding] ?: false
        // "Delete all data" is not a way around the porn-protection lock: the lock and its wait are kept
        val lock = it[Keys.pornLock]; val release = it[Keys.lockRelease]; val seen = it[Keys.maxSeen]; val wait = it[Keys.lockWait]
        it.clear()
        it[Keys.onboarding] = done
        if (lock == true) { it[Keys.pornLock] = true; it[Keys.lockRelease] = release ?: 0L; if (wait != null) it[Keys.lockWait] = wait }
        if (seen != null) it[Keys.maxSeen] = seen
    }
}
