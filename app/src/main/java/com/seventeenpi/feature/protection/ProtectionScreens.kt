package com.seventeenpi.feature.protection

import android.app.Activity
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import com.seventeenpi.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.seventeenpi.container
import com.seventeenpi.core.ai.ModelStatus
import com.seventeenpi.data.repositories.Sensitivity
import com.seventeenpi.data.repositories.UpstreamDns
import com.seventeenpi.feature.dashboard.ProtectionUiState
import com.seventeenpi.feature.dashboard.ProtectionViewModel
import com.seventeenpi.ui.components.BigNumber
import com.seventeenpi.ui.components.Divider
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.PrimaryButton
import com.seventeenpi.ui.components.SecondaryButton
import com.seventeenpi.ui.components.SectionLabel
import com.seventeenpi.ui.components.Status
import com.seventeenpi.ui.components.StatusRow
import com.seventeenpi.ui.components.ToggleRow

@Composable
private fun MessageNote(state: ProtectionUiState, vm: ProtectionViewModel) {
    state.message?.let {
        PiCard { Note(it) }
        LaunchedEffect(it) { kotlinx.coroutines.delay(4000); vm.consumeMessage() }
    }
}

/** 6. Protection activation. */
@Composable
fun ActivationScreen(state: ProtectionUiState, vm: ProtectionViewModel, onBack: () -> Unit, onPermissions: () -> Unit, onVpnPrivacy: () -> Unit = {}, onPrivateDns: () -> Unit = {}, onLockConsent: () -> Unit = {}, onSchedules: () -> Unit = {}, onBlockedApps: () -> Unit = {}, onBuddy: () -> Unit = {}) {
    val ctx = LocalContext.current
    val vpnConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) vm.enableWebsiteProtection() else vm.refresh()
    }
    val modelReady = state.model is ModelStatus.Ready
    val overlayOk = state.permissions.firstOrNull { it.kind.name == "OVERLAY" }?.granted == true

    ProtectionPage(onBack, lockCard = { MessageNote(state, vm); LockGlassCard(state, vm, onLockConsent, onPrivateDns) }) {
        SectionLabel("Accountability buddy")
        PiCard {
            Note("A friend gets an alert if you turn off protection or keep trying blocked content. Never which site or app.")
            SecondaryButton("Accountability buddy", onClick = onBuddy)
        }
        SectionLabel("Website protection")
        PiCard {
            ToggleRow(
                "Block explicit websites",
                if (state.vpnRunning) "Running as a local VPN on this phone" else "Uses a local VPN that only checks website names",
                checked = state.settings.websiteProtection && state.vpnRunning,
            ) { on ->
                if (on) {
                    val consent = VpnService.prepare(ctx)
                    if (consent == null) vm.enableWebsiteProtection() else vpnConsent.launch(consent)
                } else {
                    vm.disableWebsiteProtection()
                }
            }
            state.vpnError?.let { Note(it, warn = true) }
            Divider()
            ToggleRow("Safe Search", "Forces Google, Bing and DuckDuckGo into their strict modes", state.settings.safeSearch) { vm.setSafeSearch(it) }
            ToggleRow("YouTube Restricted Mode", "Hides mature videos on YouTube. YouTube also hides all comments while it is on. Restart YouTube after changing this.", state.settings.youtubeRestricted) { vm.setYouTubeRestricted(it) }
            Note("Works in all browsers and apps that use Android's DNS. Apps with their own encrypted DNS, or a Private DNS setting, may bypass it — see Device status.")
            Note("Only website names are checked. Emails, passwords, messages and page contents never pass through 17π.")
            SecondaryButton("How it works and what is (not) collected", onClick = onVpnPrivacy)
            state.privateDnsFilter?.let { Note("Private DNS mode is on: ${it.name} is filtering websites.") }
            SecondaryButton("Don't want the VPN icon? Use Private DNS mode", onClick = onPrivateDns)
        }

        SectionLabel("Screen Guard (cross-app)")
        PiCard {
            ToggleRow(
                "Analyse the screen",
                if (state.screenRunning) "Running · frames analysed on-device and discarded" else "Detects explicit images in other apps and covers them",
                checked = state.screenRunning,
                // under the porn-protection lock a running Screen Guard has no OFF here (LockCard: Request unlock)
                enabled = modelReady && (overlayOk || state.screenRunning) && !(state.settings.pornLock && state.screenRunning),
            ) { on -> if (on) vm.startScreenGuard() else vm.stopScreenGuard() }
            if (!modelReady) Note("Needs the AI model, which is not installed yet.", warn = true)
            if (!overlayOk) {
                Note("Needs “Display over other apps” so it can cover content.", warn = true)
                SecondaryButton("Open permission settings", onClick = onPermissions)
            }
            state.screenError?.let { Note(it, warn = true) }
            if (state.screenRunning) ScreenGuardLiveStatus()
            Note("Only the part of the screen with the picture is blurred, with no message; the rest of the app keeps working. It blurs after about 2 seconds (at once for explicit content), and again after you scroll. Android asks for consent (choose Entire screen) each time it starts and shows a screen-sharing indicator while it runs. Secure windows (banking, some video apps, private browser tabs) cannot be analysed. If a blur is wrong, tap \"Pause 1 min\" in the Screen Guard notification.")
        }

        SectionLabel("Apps, Shorts and Reels")
        ShortFormCard(state, vm, onSchedules, onBlockedApps)

        SectionLabel("Your photos and videos")
        PiCard {
            Note("Media scan checks items you pick and shows them through 17π's protected viewer. Open it from the dashboard.")
        }
    }
}

/** Shorts/Reels blocking: two switches plus the Accessibility step, with the disclosure Android expects first. */
@Composable
private fun ShortFormCard(state: ProtectionUiState, vm: ProtectionViewModel, onSchedules: () -> Unit, onBlockedApps: () -> Unit) {
    val ctx = LocalContext.current
    var disclose by remember { mutableStateOf(false) }
    PiCard {
        ToggleRow("Block YouTube Shorts", "Normal YouTube videos, search and subscriptions keep working", state.settings.blockShorts) { vm.setBlockShorts(it) }
        ToggleRow("Block Instagram Reels", "Posts, stories and messages keep working", state.settings.blockReels) { vm.setBlockReels(it) }
        val wanted = state.settings.blockShorts || state.settings.blockReels || state.settings.blockedApps.isNotEmpty()
        if (state.shortGuardOn) {
            Note(if (wanted) "Blocker is on. Opening Shorts or Reels takes you back at once." else "Blocker is ready. Turn on Shorts or Reels above.")
        } else {
            if (wanted) Note("One step left: turn on “17π Shorts/Reels blocker” (17π app blocker) in Accessibility settings.", warn = true)
            PrimaryButton("Turn on in Accessibility settings") { disclose = true }
            Note("If Android says “Restricted setting”: open App info for 17π → ⋮ (top right) → Allow restricted settings, then try again.")
        }
        val n = state.settings.schedules.count { it.enabled }
        SecondaryButton(if (n == 0) "Time blocking (schedules)" else "Time blocking · $n on", onClick = onSchedules)
        val a = state.settings.blockedApps.size
        SecondaryButton(if (a == 0) "Block apps" else "Block apps · $a blocked", onClick = onBlockedApps)
    }
    if (disclose) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { disclose = false },
            title = { Text("Shorts/Reels blocker") },
            text = {
                Text(
                    "17π uses Android's Accessibility service only to block what you chose. For apps you blocked, it sees only which app is open and goes to the home screen. " +
                        "Inside YouTube and Instagram it reads only the names of screen elements to see whether Shorts or Reels is open, then presses Back. " +
                        "It does not read your messages, text or pictures, and nothing is stored or sent. You can turn it off any time in Accessibility settings.\n\n" +
                        "Block ki hui app ke liye 17π sirf dekhta hai ki kaunsi app khuli hai. YouTube/Instagram me sirf dekhta hai ki Shorts/Reels khula hai ya nahi. Aapke message, text ya photo nahi padhta. Kuch save ya bheja nahi jata.",
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    disclose = false
                    runCatching {
                        ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }) { Text("Agree, open settings") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { disclose = false }) { Text("Not now") } },
        )
    }
}

/** Proof that Screen Guard is really looking: when the screen was last checked, and a warning when it only sees black. */
@Composable
private fun ScreenGuardLiveStatus() {
    val last by com.seventeenpi.feature.protection.screen.ScreenGuardService.lastCheckAt.collectAsState()
    val black by com.seventeenpi.feature.protection.screen.ScreenGuardService.secureScreen.collectAsState()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1000); now = System.currentTimeMillis() } }
    val ago = if (last == 0L) null else ((now - last) / 1000).coerceAtLeast(0)
    Note(if (ago == null) "Waiting for the first screen check…" else if (ago < 5) "Checking the screen now (last check ${ago}s ago)." else "Last screen check ${ago}s ago (the screen is checked while it is on and nothing is covered).")
    if (black) Note("Screen Guard sees only a black screen. Either the app on screen blocks capture (secure window), or the screen was not shared: stop Screen Guard and start it again, and choose \"Entire screen\" if Android asks.", warn = true)
}

/** 7. AI detection status. */
@Composable
fun AiStatusScreen(state: ProtectionUiState, vm: ProtectionViewModel, onBack: () -> Unit) {
    PiScaffold("AI engine", onBack) {
        PiCard {
            when (val m = state.model) {
                is ModelStatus.Ready -> {
                    StatusRow("Model", m.name, Status.ON)
                    StatusRow("Input", "${m.inputSize}×${m.inputSize} px · runs on this phone (LiteRT)", null)
                }
                ModelStatus.NotInstalled -> {
                    StatusRow("Model", "Not installed", Status.WARN)
                    Note("Add a licensed model file at app/src/main/assets/models/nsfw.tflite and rebuild. Until then 17π does not classify anything and shows no detection results. See docs/ai/MODEL.md.")
                }
                is ModelStatus.Failed -> {
                    StatusRow("Model", "Failed to load", Status.WARN)
                    Note(m.message, warn = true)
                }
            }
        }
        SectionLabel("Sensitivity")
        PiCard {
            Sensitivity.entries.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    RadioButton(selected = state.settings.sensitivity == s, onClick = { vm.setSensitivity(s) })
                    Text(
                        "${s.label} — block ≥ ${pct(s.thresholds.blockExplicit)}, blur ≥ ${pct(s.thresholds.blurExplicit)} explicit or ${pct(s.thresholds.blurSuggestive)} suggestive",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Note("Strict catches more but may blur more ordinary images by mistake. Results already stored are never relaxed.")
        }
        SectionLabel("How decisions are made")
        PiCard {
            Note("Level 1 · Normal → shown.\nLevel 2 · Suggestive → permanently blurred, no reveal.\nLevel 3 · Explicit → blocked, never shown.")
            Note("Videos: frames are sampled about every 2 seconds (up to 24). One explicit frame alone does not block a whole video; repeated explicit frames do.")
            Note("Decisions are based on the image itself, not on keywords or captions. No model is perfect — mistakes in both directions are possible.")
        }
    }
}

private fun pct(f: Float) = "${(f * 100).toInt()}%"

/** 8. Blocked websites — list management. Visited domains are never logged. */
@Composable
fun BlockedWebsitesScreen(state: ProtectionUiState, vm: ProtectionViewModel, onBack: () -> Unit) {
    var blockInput by remember { mutableStateOf("") }
    var allowInput by remember { mutableStateOf("") }
    var keywordInput by remember { mutableStateOf("") }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importList) }

    PiScaffold("Blocked websites", onBack) {
        MessageNote(state, vm)
        PiCard {
            Row(Modifier.fillMaxWidth()) {
                BigNumber(state.blocklistSize.toString(), "Domains in list", Modifier.weight(1f))
                BigNumber(state.totals.websitesBlocked.toString(), "Blocks recorded", Modifier.weight(1f))
            }
            Note("17π counts blocks but never records which websites were visited or blocked.")
        }
        SectionLabel("Import a block list")
        PiCard {
            Note("Choose a hosts-format or plain-text domain list (for example a maintained adult-content list you trust).")
            SecondaryButton("Import list file") { importer.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) }
            SecondaryButton("Remove imported list") { vm.clearImported() }
        }
        SectionLabel("Always block")
        PiCard {
            OutlinedTextField(blockInput, { blockInput = it }, label = { Text("example.com") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            PrimaryButton("Add", enabled = blockInput.isNotBlank()) { vm.addBlocked(blockInput); blockInput = "" }
            state.settings.customBlocked.sorted().forEach { d -> DomainRow(d) { vm.removeBlocked(d) } }
        }
        SectionLabel("Block keywords")
        PiCard {
            Note("Blocks every website whose name contains the word, for example “casino” blocks bestcasino.net. Works with the VPN (Private DNS mode cannot use your own lists). At least 3 letters.")
            OutlinedTextField(keywordInput, { keywordInput = it }, label = { Text("keyword") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            PrimaryButton("Add keyword", enabled = keywordInput.isNotBlank()) { vm.addKeyword(keywordInput); keywordInput = "" }
            state.settings.blockedKeywords.sorted().forEach { k -> DomainRow(k) { vm.removeKeyword(k) } }
        }
        SectionLabel("Always allow")
        PiCard {
            Note("Use for a site that was blocked by mistake (for example a medical or educational site).")
            OutlinedTextField(allowInput, { allowInput = it }, label = { Text("example.org") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            PrimaryButton("Allow", enabled = allowInput.isNotBlank()) { vm.addAllowed(allowInput); allowInput = "" }
            state.settings.customAllowed.sorted().forEach { d -> DomainRow(d) { vm.removeAllowed(d) } }
        }
    }
}

@Composable
private fun DomainRow(domain: String, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(domain, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, "Remove $domain") }
    }
}

/** 9. Protection statistics. */
@Composable
fun StatisticsScreen(state: ProtectionUiState, vm: ProtectionViewModel, onBack: () -> Unit, onScreenTime: () -> Unit = {}) {
    val t = state.totals
    PiScaffold("Statistics", onBack) {
        MessageNote(state, vm)
        PiCard(onClick = onScreenTime) {
            Text("Screen time", style = MaterialTheme.typography.titleMedium)
            Text("How long each app was on screen today and this week.", style = MaterialTheme.typography.bodyMedium)
        }
        PiCard {
            Row(Modifier.fillMaxWidth()) {
                BigNumber(t.blocked.toString(), "Blocked", Modifier.weight(1f))
                BigNumber(t.blurred.toString(), "Blurred", Modifier.weight(1f))
                BigNumber(state.today.toString(), "Today", Modifier.weight(1f))
            }
        }
        SectionLabel("By layer")
        PiCard {
            val max = maxOf(1, t.websitesBlocked, t.mediaBlocked + t.mediaBlurred, t.screenBlocked + t.screenBlurred)
            StatBar("Websites blocked", t.websitesBlocked, max)
            StatBar("Media blocked", t.mediaBlocked, max)
            StatBar("Media blurred", t.mediaBlurred, max)
            StatBar("Screen Guard blocked", t.screenBlocked, max)
            StatBar("Screen Guard blurred", t.screenBlurred, max)
        }
        Note("Only the time, layer and level of each action are stored — no images, file names or website names. Entries older than 90 days are deleted automatically.")
        SecondaryButton("Clear statistics") { vm.clearStatistics() }
    }
}

@Composable
private fun StatBar(label: String, value: Int, max: Int) {
    androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(value.toString(), style = MaterialTheme.typography.titleMedium)
        }
        LinearProgressIndicator(progress = { value / max.toFloat() }, modifier = Modifier.fillMaxWidth())
    }
}

/** 10. Device status — live state and honest coverage indicators. */
@Composable
fun DeviceStatusScreen(state: ProtectionUiState, onBack: () -> Unit, onBattery: () -> Unit) {
    val d = state.device
    PiScaffold("Device status", onBack) {
        PiCard {
            StatusRow("Device", d?.let { "${it.manufacturer} ${it.model}" } ?: "—", null)
            StatusRow("Android", d?.let { "${it.androidVersion} (API ${it.sdk})" } ?: "—", null)
        }
        SectionLabel("Coverage")
        PiCard {
            StatusRow("Website protection (VPN)", if (state.vpnRunning) "Active" else "Not running", if (state.vpnRunning) Status.ON else if (state.privateDnsFilter != null) null else Status.OFF)
            val family = state.privateDnsFilter
            when {
                family != null -> StatusRow("Private DNS mode", "On — ${family.name} blocks adult websites (no VPN needed)", Status.ON)
                d?.privateDnsActive == true -> StatusRow(
                    "Private DNS is on", "${d.privateDnsServer ?: "Automatic"} — DNS may bypass 17π. Set Private DNS to Off in Android settings for full website protection.",
                    Status.WARN,
                )
                d?.privateDnsActive == false -> StatusRow("Private DNS", "Off — website filter sees all lookups", Status.ON)
                else -> StatusRow("Private DNS", "Not available on this Android version", null)
            }
            if (d?.anotherVpnActive == true) StatusRow("Another VPN is active", "Android allows one VPN at a time; 17π website protection cannot run alongside it.", Status.WARN)
            StatusRow("Screen Guard", if (state.screenRunning) "Active" else "Not running", if (state.screenRunning) Status.ON else Status.OFF)
            StatusRow("AI engine", if (state.model is ModelStatus.Ready) "Ready" else "Not available", if (state.model is ModelStatus.Ready) Status.ON else Status.WARN)
            StatusRow(
                "Battery", if (state.batteryUnrestricted) "Unrestricted" else "Optimised — Android may stop protection in the background",
                if (state.batteryUnrestricted) Status.ON else Status.WARN, onClick = onBattery,
            )
        }
        SectionLabel("What 17π cannot cover")
        PiCard {
            Note("• Apps that use their own encrypted DNS (DoH) or VPN.\n• Secure windows that block screen capture.\n• Content shown before Screen Guard finishes analysing a frame.\n• Changes made by someone who can open Android settings and turn 17π off. App-level protection is not a device-administrator lock.")
        }
    }
}

/** 11. Battery optimisation guide. */
@Composable
fun BatteryGuideScreen(state: ProtectionUiState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pm = ctx.container.permissions
    PiScaffold("Battery guide", onBack) {
        PiCard {
            StatusRow(
                "Current setting",
                if (state.batteryUnrestricted) "17π is unrestricted" else "17π is battery-optimised",
                if (state.batteryUnrestricted) Status.ON else Status.WARN,
            )
            Note("Some phones stop background services to save battery, which can switch protection off without warning.")
        }
        PiCard {
            Text("Recommended steps", style = MaterialTheme.typography.titleMedium)
            Note("1. Open the battery-optimisation list below.\n2. Choose “All apps”, find 17π, and select “Don't optimise” / “Unrestricted”.\n3. On Samsung: Settings → Battery → Background usage limits → make sure 17π is not in “Sleeping apps”.\n4. On Xiaomi, Oppo, Vivo, Realme: also allow Autostart for 17π.\n5. For website protection, turn on Android's “Always-on VPN” for 17π in Settings → Network → VPN.")
            SecondaryButton("Open battery optimisation list") { runCatching { ctx.startActivity(pm.batteryOptimizationSettingsIntent()) } }
            SecondaryButton("Open VPN settings") { runCatching { ctx.startActivity(pm.vpnSettingsIntent()) } }
        }
        Note("Battery use: website protection only handles DNS lookups and is light. Screen Guard runs AI about once per second while active and uses noticeably more battery — switch it on when you need it.")
    }
}

/** Upstream resolver choice, shown in Settings. */
@Composable
fun UpstreamChooser(state: ProtectionUiState, vm: ProtectionViewModel) {
    UpstreamDns.entries.forEach { u ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            FilterChip(selected = state.settings.upstream == u, onClick = { vm.setUpstream(u) }, label = { Text(u.label) })
        }
    }
}
