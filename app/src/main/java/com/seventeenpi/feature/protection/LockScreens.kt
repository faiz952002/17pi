package com.seventeenpi.feature.protection

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import com.seventeenpi.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.feature.dashboard.ProtectionUiState
import com.seventeenpi.feature.dashboard.ProtectionViewModel
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.PrimaryButton
import com.seventeenpi.ui.components.SecondaryButton
import com.seventeenpi.ui.components.SectionLabel
import com.seventeenpi.ui.components.Status
import com.seventeenpi.ui.components.StatusRow

/** One line of the consent screen: Hindi first, English under it, large. */
@Composable
private fun Both(hi: String, en: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(hi, fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
        Text(en, fontSize = 15.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The first-time consent for the porn-protection lock (owner's master instructions, Dec 2026), in Hindi and English.
 * Nothing is locked until the person ticks both boxes and taps the button.
 */
@Composable
fun LockConsentScreen(state: ProtectionUiState, vm: ProtectionViewModel, onBack: () -> Unit, onPrivateDns: () -> Unit) {
    var understood by remember { mutableStateOf(false) }
    var recovery by remember { mutableStateOf(false) }
    var days by remember { mutableStateOf(1) }
    val label = com.seventeenpi.engine.ProtectionLock.label(days)
    PiScaffold("Porn protection lock", onBack) {
        PiCard {
            Both("17π aapko porn se bachane ke liye ye karega:", "17π will protect you from porn like this:")
            Both("• Porn websites block hongi.", "• Porn websites are blocked.")
            Both("• Porn videos rok di jayengi (pause + dhaka hua).", "• Porn videos are stopped (paused and covered).")
            Both("• Porn photos blur hongi.", "• Porn images are blurred.")
        }
        PiCard {
            Both("Lock ke baad in teeno ka normal OFF button nahi rahega.", "After locking, these three have no ordinary OFF switch.")
            Both("Baaki sab settings aapke haath me rahengi, VPN bhi (on ya off).", "All other settings stay yours, including the VPN (on or off).")
            Both("Band karna ho to: \"Request unlock\" dabao, chuna hua samay ($label) poora hone ke baad band kar sakte ho. Beech me cancel bhi kar sakte ho.", "To turn it off: tap \"Request unlock\"; after the wait you choose ($label) you can turn it off. You can cancel before that.")
        }
        PiCard {
            Both("Unlock ke liye kitna intezaar?", "How long should the unlock wait be?")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                com.seventeenpi.engine.ProtectionLock.CHOICES.forEach { d ->
                    androidx.compose.material3.FilterChip(selected = days == d, onClick = { days = d }, label = { Text(if (d == 1) "1 din" else "$d din") })
                }
            }
            Note("Lock ke baad ye sirf badhaya ja sakta hai, ghataya nahi. / After locking it can only be made longer, never shorter.")
        }
        PiCard {
            Text("Android ki seemayein / Android limits", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Note("• Websites without the VPN need Android's Private DNS set to a family filter. A normal app cannot lock that setting; only a device-management (Device Owner) setup can, which 17π does not do.")
            Note("• Android always lets you stop screen sharing and uninstall apps. 17π does not hide or block that; if Screen Guard is stopped, it tells you at once.")
            Note("• Detection takes 1–3 seconds and is not perfect. Secure windows (banking, some video apps) cannot be checked.")
            Note("• Nothing leaves your phone: pictures are checked on the phone and thrown away.")
            SecondaryButton("Set up Private DNS (websites without VPN)", onClick = onPrivateDns)
        }
        Check(understood, { understood = it }, "Maine samjh liya ki lock ke baad $label ke intezaar ke bina ye band nahi hoga. / I understand it cannot be turned off without the $label wait.")
        Check(recovery, { recovery = it }, "Mujhe pata hai ki Android me screen sharing rokna aur app hatana hamesha mumkin hai. / I know Android always allows stopping screen sharing and uninstalling.")
        PrimaryButton("Haan, lock karo / Yes, lock it", Modifier.fillMaxWidth(), enabled = understood && recovery && !state.settings.pornLock) {
            vm.lockPornProtection(days)
            if (!state.screenRunning) vm.startScreenGuard()
            onBack()
        }
    }
}

@Composable
private fun Check(v: Boolean, on: (Boolean) -> Unit, label: String) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { on(!v) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(v, on); Text(label, fontSize = 15.sp, lineHeight = 21.sp)
    }
}

/** On the Protection screen: the lock's state, what it covers right now, and the open 24-hour recovery. */
@Composable
fun LockCard(state: ProtectionUiState, vm: ProtectionViewModel, onConsent: () -> Unit, onPrivateDns: () -> Unit) {
    val lock = state.settings.lock
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lock.releaseRequestedAt) { while (true) { kotlinx.coroutines.delay(30_000); now = System.currentTimeMillis() } }
    SectionLabel("Porn protection lock")
    PiCard {
        if (!lock.locked) {
            Note("Lock porn protection so websites stay blocked, porn videos are stopped and porn images are blurred, with no ordinary OFF switch. Other settings and the VPN stay yours.")
            PrimaryButton("Lock porn protection", Modifier.fillMaxWidth(), onClick = onConsent)
            return@PiCard
        }
        StatusRow("Lock", "On", Status.ON)
        val websites = state.vpnRunning || state.privateDnsFilter != null
        StatusRow("Porn websites", if (state.privateDnsFilter != null) "Blocked (Private DNS: ${state.privateDnsFilter?.name})" else if (state.vpnRunning) "Blocked (VPN)" else "NOT blocked now", if (websites) Status.ON else Status.WARN)
        StatusRow("Porn images and videos", if (state.screenRunning) "Blurred / stopped (Screen Guard)" else "NOT checked now", if (state.screenRunning) Status.ON else Status.WARN)
        if (!websites) {
            Note("Websites are not blocked right now: turn on the VPN, or set Android's Private DNS to a family filter (no VPN needed).", warn = true)
            SecondaryButton("Set up Private DNS", onClick = onPrivateDns)
        }
        if (!state.screenRunning) {
            Note("Screen Guard is not running, so pictures and videos are not checked. Start it again (choose Entire screen).", warn = true)
            PrimaryButton("Start Screen Guard", Modifier.fillMaxWidth()) { vm.startScreenGuard() }
        }
        Note("Unlock wait: ${com.seventeenpi.engine.ProtectionLock.label(lock.waitDays)}")
        val longer = com.seventeenpi.engine.ProtectionLock.CHOICES.filter { it > lock.waitDays }
        if (longer.isNotEmpty()) Text("Make the wait longer (it cannot be made shorter while locked):", fontSize = 13.sp)
        if (longer.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            longer.forEach { d -> androidx.compose.material3.FilterChip(selected = false, onClick = { vm.setLockWait(d) }, label = { Text("$d din") }) }
        }
        val left = lock.waitLeft(now, state.settings.maxSeenAt)
        when {
            left == null -> SecondaryButton("Request unlock (${com.seventeenpi.engine.ProtectionLock.label(lock.waitDays)} wait)") { vm.requestUnlock() }
            left > 0 -> {
                val dd = left / 86_400_000; val h = (left / 3_600_000) % 24; val m = (left / 60_000) % 60
                Note("Unlock requested. It can be turned off in " + (if (dd > 0) "${dd}d " else "") + "${h}h ${m}m.")
                SecondaryButton("Cancel the unlock request") { vm.cancelUnlock() }
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("Turn the lock off") { vm.unlock() }
                SecondaryButton("Keep it locked") { vm.cancelUnlock() }
            }
        }
    }
}
