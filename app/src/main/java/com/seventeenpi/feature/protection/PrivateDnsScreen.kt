package com.seventeenpi.feature.protection

import android.content.Intent
import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.seventeenpi.engine.dns.PrivateDnsProviders
import com.seventeenpi.feature.dashboard.ProtectionUiState
import com.seventeenpi.feature.dashboard.ProtectionViewModel
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.PrimaryButton
import com.seventeenpi.ui.components.SecondaryButton
import com.seventeenpi.ui.components.SectionLabel

/**
 * "No VPN icon" mode: Android's own Private DNS setting pointed at a family filter.
 * Apps cannot change that setting themselves, so 17π copies the name and opens Android settings.
 * The status shown here is read from Android (LinkProperties), never assumed.
 */
@Composable
fun PrivateDnsScreen(state: ProtectionUiState, vm: ProtectionViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var chosen by remember { mutableStateOf(PrivateDnsProviders.ADGUARD_FAMILY) }
    var copied by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) { vm.refresh(); onPauseOrDispose {} }

    val d = state.device
    val active = state.privateDnsFilter
    PiScaffold("Private DNS mode", onBack) {
        PiCard {
            Text("Website protection without the VPN icon", style = MaterialTheme.typography.titleMedium)
            Note("Android's built-in Private DNS sends website names, encrypted, to a family filter that blocks adult sites. No VPN runs, so no VPN icon is shown.")
        }
        SectionLabel("Status now")
        PiCard {
            when {
                active != null -> Note("On: ${active.name}. Adult websites are blocked on every network.")
                d?.privateDnsActive == true -> Note("Private DNS is on (${d.privateDnsServer ?: "Automatic"}), but it is not a family filter, so adult sites are not blocked.", warn = true)
                d?.privateDnsActive == null -> Note("This Android version has no Private DNS. Use the normal (VPN) website protection.", warn = true)
                else -> Note("Off.")
            }
            if (state.vpnRunning) {
                Note("17π's VPN is also running, so the VPN icon still shows. Once Private DNS is on, you can turn the VPN off.", warn = active == null)
                if (active != null) SecondaryButton("Turn off 17π VPN") { vm.disableWebsiteProtection() }
            }
        }
        if (active == null) {
            SectionLabel("Choose a filter")
            PiCard {
                PrivateDnsProviders.ALL.forEach { p ->
                    val sel = p == chosen
                    SecondaryButton((if (sel) "✓ " else "") + p.name) { chosen = p; copied = false }
                    if (sel) Note(p.note)
                }
            }
            SectionLabel("Turn it on (2 steps)")
            PiCard {
                Note("1. Copy this name: ${chosen.hostname}")
                PrimaryButton(if (copied) "Copied ✓" else "Copy name") {
                    clipboard.setText(AnnotatedString(chosen.hostname)); copied = true
                }
                Note("2. In Android settings open Private DNS (often under Network & internet, Connections or More connections), choose \"Private DNS provider hostname\", paste the name and tap Save.")
                SecondaryButton("Open Android settings") {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                Note("Come back to 17π afterwards; this screen checks the setting again.")
            }
        } else {
            SectionLabel("To turn it off")
            PiCard {
                Note("Open Android settings → Private DNS → Off (or Automatic).")
                SecondaryButton("Open Android settings") {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
        }
        SectionLabel("Good to know")
        PiCard {
            Note("• The filter is run by ${(active ?: chosen).name.substringBefore(" —")}, not by 17π. Website names you visit go to them (encrypted), as with any DNS service. 17π never sees them in this mode.")
            Note("• 17π's own block list, allow list and the YouTube / Safe Search switches do not apply in this mode. What is blocked is decided by the provider.")
            Note("• Screen Guard and media scan keep working as before.")
            Note("• Anyone who can open Android settings can switch Private DNS off.")
        }
    }
}
