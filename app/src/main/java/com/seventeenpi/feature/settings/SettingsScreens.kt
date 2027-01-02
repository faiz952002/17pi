package com.seventeenpi.feature.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.seventeenpi.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.seventeenpi.BuildConfig
import com.seventeenpi.container
import com.seventeenpi.core.permissions.PermissionKind
import com.seventeenpi.feature.dashboard.ProtectionUiState
import com.seventeenpi.feature.dashboard.ProtectionViewModel
import com.seventeenpi.feature.protection.UpstreamChooser
import com.seventeenpi.ui.components.Divider
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.ToggleRow
import com.seventeenpi.ui.components.PiLogo
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.SecondaryButton
import com.seventeenpi.ui.components.SectionLabel
import com.seventeenpi.ui.components.Status
import com.seventeenpi.ui.components.StatusRow

/** 4. Permission manager — live status, grant and revoke through Android's own screens. */
@Composable
fun PermissionManagerScreen(state: ProtectionUiState, vm: ProtectionViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pm = ctx.container.permissions
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refresh() }

    PiScaffold("Permissions", onBack) {
        Note("Every permission can be revoked at any time. 17π keeps working with the features whose permissions remain.")
        state.permissions.forEach { p ->
            PiCard {
                StatusRow(
                    p.kind.title,
                    when {
                        p.kind == PermissionKind.PHOTO_PICKER -> "No permission needed"
                        p.kind == PermissionKind.SCREEN_CAPTURE -> if (p.granted) "Allowed for the current session" else "Asked each time Screen Guard starts"
                        p.granted -> "Granted"
                        else -> "Not granted"
                    },
                    when {
                        p.perSession -> null
                        p.granted -> Status.ON
                        else -> Status.OFF
                    },
                )
                Note(p.kind.why)
                when (p.kind) {
                    PermissionKind.NOTIFICATIONS ->
                        if (!p.granted && Build.VERSION.SDK_INT >= 33) {
                            SecondaryButton("Allow notifications") { notif.launch(Manifest.permission.POST_NOTIFICATIONS) }
                        } else {
                            SecondaryButton("Manage in Android settings") { runCatching { ctx.startActivity(pm.appNotificationSettingsIntent()) } }
                        }
                    PermissionKind.VPN ->
                        SecondaryButton(if (p.granted) "Revoke in VPN settings" else "Grant by turning on website protection") {
                            runCatching { ctx.startActivity(pm.vpnSettingsIntent()) }
                        }
                    PermissionKind.OVERLAY ->
                        SecondaryButton(if (p.granted) "Revoke in Android settings" else "Allow in Android settings") {
                            runCatching { ctx.startActivity(pm.overlaySettingsIntent()) }
                        }
                    PermissionKind.SCREEN_CAPTURE ->
                        if (p.granted) SecondaryButton("Stop Screen Guard (ends access)") { vm.stopScreenGuard() }
                    PermissionKind.PHOTO_PICKER -> Unit
                }
            }
        }
    }
}

/** 12. Privacy center. */
@Composable
fun PrivacyCenterScreen(state: ProtectionUiState, vm: ProtectionViewModel, onBack: () -> Unit, onVpnPrivacy: () -> Unit = {}) {
    var confirm by remember { mutableStateOf(false) }
    PiScaffold("Privacy center", onBack) {
        state.message?.let {
            PiCard { Note(it) }
            LaunchedEffect(it) { kotlinx.coroutines.delay(4000); vm.consumeMessage() }
        }
        PiCard {
            Text("What stays on this phone", style = MaterialTheme.typography.titleMedium)
            Note("• AI analysis of images, videos and screen frames.\n• Protection counters (time, layer, level only).\n• Encrypted references to media you scanned (Android Keystore, AES-256-GCM).\n• Your settings and custom domain lists.")
        }
        PiCard {
            Text("What leaves this phone", style = MaterialTheme.typography.titleMedium)
            Note("• When website protection is on, allowed DNS lookups go to the resolver chosen in Settings (as they would to your network's resolver without 17π).\n• Once a day, an update check with GitHub (switch off in App updates); nothing about you is sent.\n• Only if you join the community: your profile (name, username, email from Google), posts, photos and videos you choose to share, likes, comments, saves and reports are stored on the 17π community server (Supabase, Asia-Pacific). Shared photos and videos are viewable by link. You can delete them or your whole community account at any time.\n• 17π's own reels are streamed from GitHub when you watch them; GitHub then sees your IP address, as any website does.\n• Nothing else. No analytics, no advertising SDKs, and media you scan for protection is never uploaded.")
            SecondaryButton("How website protection works", onClick = onVpnPrivacy)
        }
        PiCard {
            Text("What 17π never does", style = MaterialTheme.typography.titleMedium)
            Note("Never records which websites you visit, never saves screenshots or frames, uses the camera and microphone only during a call you make or answer, never reads passwords or other apps' messages, never sells data. App backups are disabled so records are not copied to the cloud.")
        }
        SectionLabel("Your data")
        PiCard {
            SecondaryButton("Clear statistics") { vm.clearStatistics() }
            SecondaryButton("Delete all 17π data") { confirm = true }
            Note("Deletes statistics, scan records, imported lists and settings, and destroys the encryption key. Your photos and videos are not touched.")
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete all 17π data?") },
            text = { Text("Protection will stop and every record will be erased. This cannot be undone.") },
            confirmButton = { TextButton(onClick = { confirm = false; vm.deleteAllData() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

data class SettingsNav(
    val community: () -> Unit = {},
    val protection: () -> Unit,
    val permissions: () -> Unit,
    val ai: () -> Unit,
    val device: () -> Unit,
    val battery: () -> Unit,
    val privacy: () -> Unit,
    val about: () -> Unit,
    val updates: () -> Unit = {},
    val subscription: () -> Unit = {},
)

/** 13. Settings. */
@Composable
fun SettingsScreen(state: ProtectionUiState, vm: ProtectionViewModel, nav: SettingsNav, onBack: () -> Unit) {
    PiScaffold("Settings", onBack) {
        PiCard {
            StatusRow("Protection layers", "Website protection, Screen Guard", null, Icons.Outlined.Shield, nav.protection)
            Divider()
            StatusRow("Permissions", "Review, grant or revoke", null, Icons.Outlined.VerifiedUser, nav.permissions)
            Divider()
            StatusRow("AI engine & sensitivity", state.settings.sensitivity.label, null, Icons.Outlined.Memory, nav.ai)
            Divider()
            StatusRow("Device status", "Coverage and warnings", null, Icons.Outlined.PhoneAndroid, nav.device)
            Divider()
            StatusRow("Battery guide", "Keep protection running", null, Icons.Outlined.BatteryChargingFull, nav.battery)
            Divider()
            StatusRow("Privacy center", "Your data and deletion", null, Icons.Outlined.Lock, nav.privacy)
            Divider()
            StatusRow("Community profile", "Posts, saved, sign out, delete account", null, Icons.Outlined.Groups, nav.community)
            Divider()
            StatusRow("Subscription", "₹29/month · first 7 days free", null, Icons.Outlined.WorkspacePremium, nav.subscription)
            Divider()
            StatusRow("App updates", "Check for a new version", null, Icons.Outlined.SystemUpdate, nav.updates)
            Divider()
            StatusRow("About 17π", "Version ${BuildConfig.VERSION_NAME}", null, Icons.Outlined.Info, nav.about)
        }
        SectionLabel("Appearance and language / रूप और भाषा")
        PiCard {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            ToggleRow("Light theme", "A light background instead of dark navy", com.seventeenpi.ui.components.Appearance.light) { com.seventeenpi.ui.components.Appearance.setLight(ctx, it) }
        }
        SectionLabel("Language / भाषा")
        PiCard {
            LanguagePicker()
        }
        SectionLabel("DNS resolver for allowed websites")
        PiCard {
            UpstreamChooser(state, vm)
            Note("Takes effect immediately if website protection is running.")
        }
    }
}

/** The app language: every language in its own script, with its English name. Course lessons stay in English. */
@Composable
private fun LanguagePicker() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val A = com.seventeenpi.ui.components.Appearance
    A.LANGUAGES.forEach { l ->
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().clickable { A.setLanguage(ctx, l.code) }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.RadioButton(selected = A.lang == l.code, onClick = { A.setLanguage(ctx, l.code) })
            androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
            androidx.compose.material3.Text(l.native, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (l.native != l.english) androidx.compose.material3.Text(l.english, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Note("Course lessons stay in English.")
}

/** 14. About. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    PiScaffold("About 17π", onBack) {
        PiCard {
            PiLogo(64.dp)
            Text("17π", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Note("Version ${BuildConfig.VERSION_NAME}")
            Note("Block explicit content. Blur inappropriate content. Keep normal internet free.")
        }
        PiCard {
            Text("Principles", style = MaterialTheme.typography.titleMedium)
            Note("Permission first. Privacy always. Protection where Android allows it — and honesty about where it does not.")
        }
        PiCard {
            Text("Protection levels", style = MaterialTheme.typography.titleMedium)
            Note("Normal content is allowed. Suggestive content is blurred permanently. Explicit content is blocked.")
        }
        PiCard {
            Text("AI model", style = MaterialTheme.typography.titleMedium)
            Note("17π runs an image classifier on-device with LiteRT (TensorFlow Lite). Model: nsfw_model by The nsfw_model Developers (github.com/GantMan/nsfw_model), MIT License, © 2020. It runs only on this phone.")
        }
        PiCard {
            Text("Important", style = MaterialTheme.typography.titleMedium)
            Note("17π is app-level protection. It is not a device-administrator lock and cannot stop someone with access to Android settings from turning it off. No filter catches everything.")
        }
    }
}

