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
)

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
    )

    suspend fun setOnboardingDone() = context.dataStore.edit { it[Keys.onboarding] = true }
    suspend fun setWebsiteProtection(on: Boolean) = context.dataStore.edit { it[Keys.website] = on }
    suspend fun setSafeSearch(on: Boolean) = context.dataStore.edit { it[Keys.safeSearch] = on }
    suspend fun setYouTubeRestricted(on: Boolean) = context.dataStore.edit { it[Keys.youtube] = on }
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
        it.clear()
        it[Keys.onboarding] = done
    }
}
