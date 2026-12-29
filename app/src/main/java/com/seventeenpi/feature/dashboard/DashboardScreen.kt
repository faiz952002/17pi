package com.seventeenpi.feature.dashboard

import android.app.Activity
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.seventeenpi.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.BuildConfig
import com.seventeenpi.container
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seventeenpi.core.ai.ModelStatus
import com.seventeenpi.engine.growth.Change
import com.seventeenpi.engine.growth.Durations
import com.seventeenpi.feature.growth.GrowthUi
import com.seventeenpi.ui.components.GlassCard
import com.seventeenpi.ui.components.Bright
import com.seventeenpi.ui.components.BrightBackground
import com.seventeenpi.ui.components.ColorSwitch
import com.seventeenpi.ui.components.PillButton
import com.seventeenpi.ui.components.SoftPill
import com.seventeenpi.ui.components.TintTile
import com.seventeenpi.ui.components.WhiteCard
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import com.seventeenpi.ui.components.GradientButton
import com.seventeenpi.ui.components.MountainScene
import com.seventeenpi.ui.components.Neon
import com.seventeenpi.ui.components.NeonBadge
import com.seventeenpi.ui.components.NeonSwitch
import com.seventeenpi.ui.components.ProgressRing
import com.seventeenpi.ui.components.ShieldArt
import com.seventeenpi.ui.components.StatCard

data class DashboardNav(
    val activation: () -> Unit,
    val aiStatus: () -> Unit,
    val websites: () -> Unit,
    val statistics: () -> Unit,
    val device: () -> Unit,
    val permissions: () -> Unit,
    val media: () -> Unit,
    val settings: () -> Unit,
    val development: () -> Unit = {},
    val skills: () -> Unit = {},
    val goals: () -> Unit = {},
    val mind: () -> Unit = {},
    val productivity: () -> Unit = {},
    val update: () -> Unit = {},
    val privateDns: () -> Unit = {},
)

/** Active protection layers out of 4 (website, YouTube, Screen Guard, Safe Search), as on the dashboard. */
fun activeLayers(state: ProtectionUiState): Int {
    val dns = state.privateDnsFilter
    val websiteOn = dns != null || (state.settings.websiteProtection && state.vpnRunning)
    val ytOn = if (dns != null) dns.enforcesYouTubeRestricted else state.settings.youtubeRestricted
    val safeOn = if (dns != null) dns.enforcesSafeSearch else state.settings.safeSearch
    return listOf(websiteOn, ytOn && websiteOn, state.screenRunning, safeOn && websiteOn).count { it }
}

/** 5. Main dashboard ("bright" design, Dec 2026). Every number and switch is real; nothing is simulated. */
@Composable
fun DashboardScreen(state: ProtectionUiState, nav: DashboardNav, vm: ProtectionViewModel? = null, growth: GrowthUi = GrowthUi()) {
    BrightBackground {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header(state, nav)
            UpdateBanner(nav.update)
            Hero(state, nav.activation)
            SosButton()
            Stats(state, growth, nav.statistics)
            Layers(state, nav, vm)
            Banner(nav.goals)
            Development(nav)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 420.dp) {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DeviceCard(state, nav.device, Modifier.weight(1f).fillMaxHeight())
                        ProgressCard(state, growth, nav.development, Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        DeviceCard(state, nav.device, Modifier.fillMaxWidth())
                        ProgressCard(state, growth, nav.development, Modifier.fillMaxWidth())
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** One tap to the SOS screen when an urge comes. */
@Composable
private fun SosButton() {
    val ctx = LocalContext.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Bright.Red.copy(alpha = 0.85f))
            .clickable(role = androidx.compose.ui.semantics.Role.Button) { ctx.startActivity(com.seventeenpi.feature.growth.SosActivity.intent(ctx)) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("SOS", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(12.dp))
        Text("Urge right now? Tap for help", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
    }
}

/** Things that need attention (shown as the bell dot). */
fun warnings(s: ProtectionUiState): Int {
    var n = 0
    if (!s.anyProtectionActive) n++
    if (!s.batteryUnrestricted) n++
    if (s.permissions.any { !it.granted && !it.perSession }) n++
    if ((s.device?.privateDnsActive == true && s.privateDnsFilter == null) || s.device?.anotherVpnActive == true) n++
    return n
}

@Composable
private fun Header(state: ProtectionUiState, nav: DashboardNav) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(com.seventeenpi.R.drawable.logo_17pi), "17π logo",
            Modifier.size(54.dp).clip(CircleShape),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("17π", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Safe. Focused. Growing.", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 2, lineHeight = 14.sp)
        }
        // The bell shows real things that need attention (open Device status); the dot only when there are some.
        Box {
            IconButton(onClick = nav.device, modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))) {
                Icon(Icons.Rounded.NotificationsNone, "Things that need attention", tint = Color.White, modifier = Modifier.size(26.dp))
            }
            if (warnings(state) > 0) Box(Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp).size(10.dp).clip(CircleShape).background(Bright.Red))
        }
        Spacer(Modifier.width(6.dp))
        IconButton(onClick = nav.settings, modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))) {
            Icon(Icons.Rounded.Settings, "Settings", tint = Color.White)
        }
    }
}

/** Shown only when a newer released version exists (checked on app start, at most once a day). */
@Composable
private fun UpdateBanner(onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val updater = ctx.container.updater
    val status by updater.status.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        if (updater.enabled && status is com.seventeenpi.core.update.UpdateStatus.Idle && ctx.container.settings.current().autoUpdateCheck) updater.check()
    }
    val s = status
    if (s is com.seventeenpi.core.update.UpdateStatus.Available) {
        WhiteCard(Modifier.fillMaxWidth(), color = Bright.GreenTint, padding = PaddingValues(12.dp), onClick = onOpen) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Update available: ${s.manifest.versionName}", color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Your data and settings stay.", color = Bright.InkMuted, fontSize = 12.sp)
                }
                PillButton("Update Now", Bright.Green, onClick = onOpen)
            }
        }
    }
}

@Composable
private fun Hero(state: ProtectionUiState, onDetails: () -> Unit) {
    val on = state.anyProtectionActive
    WhiteCard(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp), onClick = onDetails) {
        Row(Modifier.fillMaxWidth().heightIn(min = 170.dp), verticalAlignment = Alignment.CenterVertically) {
            ShieldArt(Modifier.weight(0.4f).height(150.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(0.6f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftPill(
                    if (on) "Protection Active" else "Protection Off",
                    if (on) Bright.GreenTint else Bright.YellowTint, if (on) Color(0xFF14532D) else Color(0xFF713F12),
                    if (on) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber, if (on) Bright.Green else Color(0xFFB45309),
                )
                Text(if (on) "You're Protected!" else "Not protected yet", color = Bright.Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp)
                Text(if (on) "Safe on internet. Focused in life." else "Switch on a protection layer below.", color = Bright.InkMuted, fontSize = 13.sp)
                PillButton("View Details", Bright.Blue, icon = Icons.AutoMirrored.Rounded.ArrowForward, onClick = onDetails)
            }
        }
    }
}

@Composable
private fun Stats(state: ProtectionUiState, g: GrowthUi, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BrightStat(Icons.Rounded.Block, Bright.Red, Bright.RedTint, state.totals.blocked.toString(), "Blocked",
            Change.label(Change.percent(g.blockedWeek.toLong(), g.blockedLastWeek.toLong())), Modifier.weight(1f), onClick)
        BrightStat(Icons.Rounded.VisibilityOff, Bright.Blue, Bright.BlueTint, state.totals.blurred.toString(), "Blurred",
            Change.label(Change.percent(g.blurredWeek.toLong(), g.blurredLastWeek.toLong())), Modifier.weight(1f), onClick)
        BrightStat(Icons.Rounded.Schedule, Bright.Green, Bright.GreenTint, Durations.minutes(g.week.protectedMinutes), "Protected Time",
            Change.label(Change.percent(g.week.protectedMinutes, g.week.protectedMinutesLastWeek)), Modifier.weight(1f), onClick)
    }
}

@Composable
private fun BrightStat(icon: ImageVector, color: Color, tint: Color, value: String, label: String, change: String?, modifier: Modifier, onClick: () -> Unit) {
    TintTile(tint, modifier.fillMaxHeight(), padding = PaddingValues(vertical = 14.dp, horizontal = 6.dp), onClick = onClick) {
        Icon(icon, null, tint = color, modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(6.dp))
        Text(value, color = Bright.Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = Bright.Ink, fontSize = 12.sp, maxLines = 2, lineHeight = 14.sp, textAlign = TextAlign.Center)
        if (change != null) Text(change, color = Bright.InkMuted, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun Layers(state: ProtectionUiState, nav: DashboardNav, vm: ProtectionViewModel?) {
    val ctx = LocalContext.current
    val vpnConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) vm?.enableWebsiteProtection() else vm?.refresh()
    }
    // Private DNS mode: the provider filters (no VPN icon). Its switches are set by the provider, not 17π.
    val dns = state.privateDnsFilter
    val websiteOn = dns != null || (state.settings.websiteProtection && state.vpnRunning)
    val ytOn = if (dns != null) dns.enforcesYouTubeRestricted else state.settings.youtubeRestricted
    val safeOn = if (dns != null) dns.enforcesSafeSearch else state.settings.safeSearch
    val screenOn = state.screenRunning
    val active = listOf(websiteOn, ytOn && websiteOn, screenOn, safeOn && websiteOn).count { it }

    WhiteCard(Modifier.fillMaxWidth(), padding = PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Shield, null, tint = Bright.Blue, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            Text("Protection Layers", color = Bright.Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
            SoftPill(if (active == 4) "All Active" else "$active of 4 active", Color(0xFFF1F2F6), Bright.Ink, onClick = nav.activation)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            LayerTile(Icons.Rounded.Language, Bright.Blue, Bright.BlueTint, "Website\nProtection", websiteOn, Modifier.weight(1f), onOpen = if (dns != null) nav.privateDns else nav.websites) { on ->
                if (dns != null) nav.privateDns()
                else if (on) {
                    val consent = VpnService.prepare(ctx)
                    if (consent != null) vpnConsent.launch(consent) else vm?.enableWebsiteProtection()
                } else vm?.disableWebsiteProtection()
            }
            LayerTile(Icons.Rounded.SmartDisplay, Bright.Red, Bright.RedTint, "YouTube\nRestricted\nMode", ytOn, Modifier.weight(1f), onOpen = nav.activation) { if (dns != null) nav.privateDns() else vm?.setYouTubeRestricted(it) }
            LayerTile(Icons.Rounded.Shield, Bright.Green, Bright.GreenTint, "Screen\nGuard", screenOn, Modifier.weight(1f), onOpen = nav.activation) { on ->
                val overlayOk = state.permissions.firstOrNull { it.kind.name == "OVERLAY" }?.granted == true
                when {
                    !on -> vm?.stopScreenGuard()
                    state.model !is ModelStatus.Ready -> nav.aiStatus()
                    !overlayOk -> nav.activation() // asks for "Display over other apps" there
                    else -> vm?.startScreenGuard()
                }
            }
            LayerTile(Icons.Rounded.Search, Color(0xFFF59E0B), Bright.YellowTint, "Safe\nSearch", safeOn, Modifier.weight(1f), onOpen = nav.activation) { if (dns != null) nav.privateDns() else vm?.setSafeSearch(it) }
            // The AI engine has no on/off: it is either ready or not. Shown as status, never as a fake switch.
            TintTile(Bright.PurpleTint, Modifier.weight(1f).fillMaxHeight(), padding = PaddingValues(vertical = 10.dp, horizontal = 2.dp), onClick = nav.aiStatus) {
                Icon(Icons.Rounded.Memory, null, tint = Bright.Purple, modifier = Modifier.size(30.dp))
                Text("AI\nEngine", color = Bright.Ink, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 4.dp).weight(1f))
                val ready = state.model is ModelStatus.Ready
                Text(if (ready) "Ready" else "Not ready", color = if (ready) Bright.Green else Color(0xFFB45309), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (dns != null) {
            Spacer(Modifier.height(8.dp))
            Text("Private DNS mode: ${dns.name} filters websites. Tap a switch to change it.", color = Bright.InkMuted, fontSize = 12.sp)
        } else if (!state.vpnRunning && (ytOn || safeOn)) {
            Spacer(Modifier.height(8.dp))
            Text("YouTube Restricted Mode and Safe Search work while Website Protection is on.", color = Bright.InkMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun LayerTile(icon: ImageVector, color: Color, tint: Color, title: String, checked: Boolean, modifier: Modifier, onOpen: () -> Unit, onChange: (Boolean) -> Unit) {
    TintTile(tint, modifier.fillMaxHeight(), padding = PaddingValues(vertical = 10.dp, horizontal = 1.dp), onClick = onOpen) {
        Icon(icon, null, tint = color, modifier = Modifier.size(30.dp))
        Text(title, color = Bright.Ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, lineHeight = 12.sp, maxLines = 4, modifier = Modifier.padding(vertical = 4.dp).weight(1f))
        Box(Modifier.scale(0.8f)) { ColorSwitch(checked, color) { onChange(it) } }
    }
}

@Composable
private fun Banner(onKeepGoing: () -> Unit) {
    WhiteCard(Modifier.fillMaxWidth(), color = Bright.Lavender, padding = PaddingValues(14.dp), onClick = onKeepGoing) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.EmojiEvents, null, tint = Color(0xFFF5B301), modifier = Modifier.size(56.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Small Steps. Big Change.", color = Bright.Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp)
                Text("You're on the right path!", color = Bright.InkMuted, fontSize = 13.sp)
                PillButton("Keep Going", Bright.Purple, icon = Icons.AutoMirrored.Rounded.ArrowForward, onClick = onKeepGoing)
            }
        }
    }
}

@Composable
private fun Development(nav: DashboardNav) {
    WhiteCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.TrendingUp, null, tint = Bright.Green, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Personal Development", color = Bright.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, lineHeight = 19.sp)
                Text("Build a better you, every day.", color = Bright.InkMuted, fontSize = 12.sp, maxLines = 1)
            }
            SoftPill("Explore", Bright.PurpleTint, Bright.Purple, onClick = nav.development)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DevTile(Icons.Rounded.AutoStories, "Learn New Skills", Bright.Blue, Modifier.weight(1f), nav.skills)
            DevTile(Icons.Rounded.TrackChanges, "Achieve Your Goals", Color(0xFF9333EA), Modifier.weight(1f), nav.goals)
            DevTile(Icons.Rounded.Spa, "Mind & Health", Color(0xFF16A34A), Modifier.weight(1f), nav.mind)
            DevTile(Icons.Rounded.BarChart, "Productivity", Bright.Orange, Modifier.weight(1f), nav.productivity)
        }
    }
}

@Composable
private fun DevTile(icon: ImageVector, title: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.fillMaxHeight().clip(shape).background(color)
            .clickable(role = Role.Button, onClick = onClick).padding(vertical = 14.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(36.dp))
        Text(title, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 12.sp)
    }
}

@Composable
private fun DeviceCard(state: ProtectionUiState, onClick: () -> Unit, modifier: Modifier) {
    val granted = state.permissions.count { it.granted && !it.perSession }
    val total = state.permissions.count { !it.perSession }
    val ok = state.batteryUnrestricted && granted == total && (state.device?.privateDnsActive != true || state.privateDnsFilter != null) && state.device?.anotherVpnActive != true
    WhiteCard(modifier, padding = PaddingValues(14.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.PhoneAndroid, null, tint = Bright.Blue, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text("Device Status", color = Bright.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(if (ok) "All Systems Optimal" else "Needs attention", color = if (ok) Bright.Green else Color(0xFFB45309), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = Bright.InkMuted)
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoLine(Icons.Rounded.BatteryChargingFull, "Battery", if (state.batteryUnrestricted) "Unrestricted" else "Optimised", state.batteryUnrestricted)
            InfoLine(Icons.Rounded.VerifiedUser, "Permissions", if (granted == total) "Granted" else "$granted of $total", granted == total)
            InfoLine(Icons.Rounded.Info, "Version", BuildConfig.VERSION_NAME.substringBefore('-'), true)
        }
    }
}

@Composable
private fun InfoLine(icon: ImageVector, label: String, value: String, good: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Bright.InkMuted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Bright.InkMuted, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1)
        Text(value, color = if (good) Bright.Green else Color(0xFFB45309), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun ProgressCard(state: ProtectionUiState, g: GrowthUi, onClick: () -> Unit, modifier: Modifier) {
    WhiteCard(modifier, padding = PaddingValues(14.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.BarChart, null, tint = Bright.Purple, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(6.dp))
            Column {
                Text("Your Progress", color = Bright.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("This Week", color = Bright.InkMuted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Mini("Focus Time", Durations.minutes(g.week.focusMinutes + g.week.learningMinutes), Bright.Blue)
            Mini("Blocked", g.blockedWeek.toString(), Bright.Red)
            Mini("Goals Met", "${g.week.goals.daysAllDone}/7", Bright.Green)
            Mini("Goals", g.week.goals.completionPercent?.let { "$it%" } ?: "—", Bright.Purple)
        }
    }
}

@Composable
private fun Mini(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = Bright.InkMuted, fontSize = 11.sp, maxLines = 1)
    }
}
