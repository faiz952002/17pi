package com.seventeenpi.core.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.seventeenpi.feature.protection.screen.ScreenGuardService

enum class PermissionKind(
    val title: String,
    val why: String,
    val usedBy: String,
    val requiredFor: String,
) {
    NOTIFICATIONS(
        "Notifications",
        "Shows a persistent notice whenever protection is running, so it is never hidden from you. Notifications never contain images or website names.",
        "Website protection, Screen Guard",
        "Recommended",
    ),
    VPN(
        "Local VPN (website filter)",
        "Creates a VPN that runs only on this phone and receives only DNS lookups (website names). Each name is checked against the adult-site list on the phone. Emails, passwords, messages and page contents never pass through it, and no browsing history is kept. Allowed lookups go to the resolver chosen in Settings.",
        "Website protection",
        "Website protection",
    ),
    OVERLAY(
        "Display over other apps",
        "Lets Screen Guard draw a protective shield on top of another app when explicit content is detected. Without it, Screen Guard can detect but not cover content.",
        "Screen Guard",
        "Screen Guard",
    ),
    SCREEN_CAPTURE(
        "Screen analysis (asked each session)",
        "Android asks for your consent every time Screen Guard starts. Frames are analysed on this phone and discarded immediately. Nothing is saved or uploaded. A notification and the system's screen-sharing indicator stay visible the whole time.",
        "Screen Guard",
        "Screen Guard",
    ),
    PHOTO_PICKER(
        "Photos and videos you choose",
        "Uses the system Photo Picker, so 17π only sees the specific items you pick. No storage permission is requested.",
        "Media scan",
        "No permission needed",
    ),
}

data class PermissionState(
    val kind: PermissionKind,
    val granted: Boolean,
    /** True when the state can only be granted per session or needs no grant. */
    val perSession: Boolean = false,
)

/**
 * Single source of truth for permission state. It reads state only and never tries
 * to grant itself anything — every grant goes through Android's own UI.
 */
class PermissionManager(private val context: Context) {

    fun notificationsGranted(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun vpnPrepared(): Boolean = VpnService.prepare(context) == null

    fun overlayGranted(): Boolean = Settings.canDrawOverlays(context)

    fun ignoringBatteryOptimizations(): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    fun snapshot(): List<PermissionState> = listOf(
        PermissionState(PermissionKind.NOTIFICATIONS, notificationsGranted()),
        PermissionState(PermissionKind.VPN, vpnPrepared()),
        PermissionState(PermissionKind.OVERLAY, overlayGranted()),
        PermissionState(PermissionKind.SCREEN_CAPTURE, ScreenGuardService.isRunning.value, perSession = true),
        PermissionState(PermissionKind.PHOTO_PICKER, true, perSession = true),
    )

    // --- Intents that open Android's own screens (for granting or revoking) ---

    fun vpnSettingsIntent() = Intent(Settings.ACTION_VPN_SETTINGS)

    fun overlaySettingsIntent() =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

    fun appNotificationSettingsIntent(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            appDetailsIntent()
        }

    fun appDetailsIntent() =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

    /** Opens the system list; the user decides. 17π does not request the exemption directly. */
    fun batteryOptimizationSettingsIntent() = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
}
