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
import androidx.compose.material3.Text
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

/** 5. Main dashboard (neon design, Dec 2026). Every number and switch is real; nothing is simulated. */
@Composable
fun DashboardScreen(state: ProtectionUiState, nav: DashboardNav, vm: ProtectionViewModel? = null, growth: GrowthUi = GrowthUi()) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Header(state, nav)
        UpdateBanner(nav.update)
        Hero(state, nav.activation)
        Stats(state, growth, nav.statistics)
        Layers(state, nav, vm)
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
        Banner(nav.goals)
        Spacer(Modifier.height(8.dp))
    }
}

private fun warnings(s: ProtectionUiState): Int {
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
        Box(
            Modifier.size(52.dp).shadow(12.dp, RoundedCornerShape(16.dp), ambientColor = Neon.Purple, spotColor = Neon.Purple)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(Neon.Cyan, Neon.Blue, Neon.Purple, Neon.Pink))),
            contentAlignment = Alignment.Center,
        ) { Text("π", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("17π", color = Neon.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Safe. Focused. Growing.", color = Neon.Muted, fontSize = 12.sp, maxLines = 1, softWrap = false)
        }
        // The bell shows real things that need attention (open Device status); the dot only when there are some.
        Box {
            IconButton(onClick = nav.device) { Icon(Icons.Rounded.NotificationsNone, "Things that need attention", tint = Neon.Text, modifier = Modifier.size(28.dp)) }
            if (warnings(state) > 0) Box(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp).size(10.dp).clip(CircleShape).background(Neon.Rose))
        }
        IconButton(onClick = nav.settings, modifier = Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF161C42))) {
            Icon(Icons.Rounded.Settings, "Settings", tint = Neon.Text)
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
        GlassCard(Neon.Green, Modifier.fillMaxWidth(), padding = PaddingValues(12.dp), onClick = onOpen) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Update available: ${s.manifest.versionName}", color = Neon.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Your data and settings stay.", color = Neon.Muted, fontSize = 12.sp)
                }
                GradientButton("Update Now", compact = true, onClick = onOpen)
            }
        }
    }
}

@Composable
private fun Hero(state: ProtectionUiState, onDetails: () -> Unit) {
    val on = state.anyProtectionActive
    GlassCard(Neon.Violet, Modifier.fillMaxWidth(), padding = PaddingValues(0.dp), onClick = onDetails) {
        Box(Modifier.fillMaxWidth()) {
            Row(Modifier.matchParentSize()) {
                Spacer(Modifier.weight(0.4f))
                MountainScene(Modifier.weight(0.6f).fillMaxHeight(), figure = false)
            }
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0.35f to Neon.Glass, 0.8f to Color.Transparent)))
            Row(Modifier.fillMaxWidth().heightIn(min = 190.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ShieldArt(Modifier.weight(0.4f).height(160.dp))
                Column(Modifier.weight(0.6f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeonBadge(if (on) "Protection Active" else "Protection Off", if (on) Neon.Green else Neon.Warn, if (on) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber)
                    Text(if (on) "You're Protected!" else "Not protected yet", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, lineHeight = 25.sp)
                    Text(if (on) "Safe on internet. Focused in life." else "Switch on a protection layer below.", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    GradientButton("View Details", compact = true, onClick = onDetails)
                }
            }
        }
    }
}

@Composable
private fun Stats(state: ProtectionUiState, g: GrowthUi, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard(Icons.Rounded.Block, Neon.Rose, state.totals.blocked.toString(), "Blocked",
            Change.label(Change.percent(g.blockedWeek.toLong(), g.blockedLastWeek.toLong())), Neon.Purple, Modifier.weight(1f), onClick)
        StatCard(Icons.Rounded.VisibilityOff, Neon.Cyan, state.totals.blurred.toString(), "Blurred",
            Change.label(Change.percent(g.blurredWeek.toLong(), g.blurredLastWeek.toLong())), Neon.Blue, Modifier.weight(1f), onClick)
        StatCard(Icons.Rounded.Schedule, Neon.Orange, Durations.minutes(g.week.protectedMinutes), "Protected Time",
            Change.label(Change.percent(g.week.protectedMinutes, g.week.protectedMinutesLastWeek)), Neon.Orange, Modifier.weight(1f), onClick)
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

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Shield, null, tint = Neon.Cyan, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(10.dp))
        Text("Protection Layers", color = Neon.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
        NeonBadge(if (active == 4) "All Active" else "$active of 4 active", if (active == 4) Neon.Green else Neon.Warn, if (active == 4) Icons.Rounded.CheckCircle else null)
    }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        LayerCard(Icons.Rounded.Language, Neon.Blue, "Website\nProtection", websiteOn, Modifier.weight(1f), onOpen = if (dns != null) nav.privateDns else nav.websites) { on ->
            if (dns != null) nav.privateDns()
            else if (on) {
                val consent = VpnService.prepare(ctx)
                if (consent != null) vpnConsent.launch(consent) else vm?.enableWebsiteProtection()
            } else vm?.disableWebsiteProtection()
        }
        LayerCard(Icons.Rounded.SmartDisplay, Neon.Pink, "YouTube\nRestricted\nMode", ytOn, Modifier.weight(1f), onOpen = nav.activation) { if (dns != null) nav.privateDns() else vm?.setYouTubeRestricted(it) }
        LayerCard(Icons.Rounded.Shield, Neon.Green, "Screen\nGuard", screenOn, Modifier.weight(1f), onOpen = nav.activation) { on ->
            val overlayOk = state.permissions.firstOrNull { it.kind.name == "OVERLAY" }?.granted == true
            when {
                !on -> vm?.stopScreenGuard()
                state.model !is ModelStatus.Ready -> nav.aiStatus()
                !overlayOk -> nav.activation() // asks for "Display over other apps" there
                else -> vm?.startScreenGuard()
            }
        }
        LayerCard(Icons.Rounded.Search, Neon.Orange, "Safe\nSearch", safeOn, Modifier.weight(1f), onOpen = nav.activation) { if (dns != null) nav.privateDns() else vm?.setSafeSearch(it) }
        // The AI engine has no on/off: it is either ready or not. Shown as status, never as a fake switch.
        GlassCard(Neon.Purple, Modifier.weight(1f).fillMaxHeight(), padding = PaddingValues(vertical = 10.dp, horizontal = 4.dp), onClick = nav.aiStatus) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Memory, null, tint = Neon.Violet, modifier = Modifier.size(28.dp))
                Text("AI\nEngine", color = Neon.Text, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
                val ready = state.model is ModelStatus.Ready
                Text(if (ready) "Ready" else "Not ready", color = if (ready) Neon.Lime else Neon.Warn, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (dns != null) {
        Text("Private DNS mode: ${dns.name} filters websites. Tap a switch to change it.", color = Neon.Muted, fontSize = 12.sp)
    } else if (!state.vpnRunning && (ytOn || safeOn)) {
        Text("YouTube Restricted Mode and Safe Search work while Website Protection is on.", color = Neon.Muted, fontSize = 12.sp)
    }
}

@Composable
private fun LayerCard(icon: ImageVector, accent: Color, title: String, checked: Boolean, modifier: Modifier, onOpen: () -> Unit, onChange: (Boolean) -> Unit) {
    GlassCard(accent, modifier.fillMaxHeight(), padding = PaddingValues(vertical = 10.dp, horizontal = 2.dp), onClick = onOpen) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(28.dp))
            Text(title, color = Neon.Text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, lineHeight = 13.sp, softWrap = false, modifier = Modifier.padding(vertical = 4.dp))
            Box(Modifier.scale(0.78f)) { NeonSwitch(checked, accent) { onChange(it) } }
        }
    }
}

@Composable
private fun Development(nav: DashboardNav) {
    GlassCard(Neon.Purple, Modifier.fillMaxWidth(), padding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Insights, null, tint = Neon.Lime, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Personal Development", color = Neon.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("Build a better you, every day.", color = Neon.Muted, fontSize = 12.sp, maxLines = 1)
            }
            GradientButton("Explore", compact = true, onClick = nav.development)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DevTile(Icons.Rounded.AutoStories, "Learn New Skills", "Grow Knowledge", listOf(Color(0xFF1D4ED8), Color(0xFF0EA5E9)), Modifier.weight(1f), nav.skills)
            DevTile(Icons.Rounded.TrackChanges, "Achieve Your Goals", "Stay Motivated", listOf(Color(0xFF6D28D9), Color(0xFFC026D3)), Modifier.weight(1f), nav.goals)
            DevTile(Icons.Rounded.Spa, "Mind & Health", "Stay Calm & Fit", listOf(Color(0xFF047857), Color(0xFF14B8A6)), Modifier.weight(1f), nav.mind)
            DevTile(Icons.Rounded.BarChart, "Productivity", "Do More", listOf(Color(0xFFC2410C), Color(0xFFF59E0B)), Modifier.weight(1f), nav.productivity)
        }
    }
}

@Composable
private fun DevTile(icon: ImageVector, title: String, subtitle: String, colors: List<Color>, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxHeight().shadow(10.dp, shape, ambientColor = colors.last(), spotColor = colors.last()).clip(shape)
            .background(Brush.verticalGradient(colors)).border(1.dp, Color.White.copy(alpha = 0.25f), shape)
            .clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(34.dp))
        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 14.sp)
        Text(subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, textAlign = TextAlign.Center, lineHeight = 12.sp)
    }
}

@Composable
private fun DeviceCard(state: ProtectionUiState, onClick: () -> Unit, modifier: Modifier) {
    val granted = state.permissions.count { it.granted && !it.perSession }
    val total = state.permissions.count { !it.perSession }
    val ok = state.batteryUnrestricted && granted == total && (state.device?.privateDnsActive != true || state.privateDnsFilter != null) && state.device?.anotherVpnActive != true
    GlassCard(Neon.Blue, modifier, padding = PaddingValues(12.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.PhoneAndroid, null, tint = Neon.Cyan, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(6.dp))
            Column {
                Text("Device Status", color = Neon.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(if (ok) "All Systems Optimal" else "Needs attention", color = if (ok) Neon.Lime else Neon.Warn, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.BatteryChargingFull, null, tint = Neon.Cyan, modifier = Modifier.size(48.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoLine(Icons.Rounded.BatteryChargingFull, "Battery", if (state.batteryUnrestricted) "Unrestricted" else "Optimised", state.batteryUnrestricted)
                InfoLine(Icons.Rounded.VerifiedUser, "Permissions", if (granted == total) "Granted" else "$granted of $total", granted == total)
                InfoLine(Icons.Rounded.Info, "Version", BuildConfig.VERSION_NAME.substringBefore('-'), true)
            }
        }
    }
}

@Composable
private fun InfoLine(icon: ImageVector, label: String, value: String, good: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Neon.Muted, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = Neon.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1)
        Text(value, color = if (good) Neon.Lime else Neon.Warn, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun ProgressCard(state: ProtectionUiState, g: GrowthUi, onClick: () -> Unit, modifier: Modifier) {
    GlassCard(Neon.Purple, modifier, padding = PaddingValues(12.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.BarChart, null, tint = Neon.Violet, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(6.dp))
            Column {
                Text("Your Progress", color = Neon.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("This Week", color = Neon.Muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(g.week.goals.completionPercent, 96.dp)
            Spacer(Modifier.width(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Mini("Focus Time", Durations.minutes(g.week.focusMinutes + g.week.learningMinutes), Neon.Cyan)
                Mini("Blocked", g.blockedWeek.toString(), Neon.Orange)
                Mini("Goals Met", "${g.week.goals.daysAllDone}/7", Neon.Orange)
            }
        }
    }
}

@Composable
private fun Mini(label: String, value: String, color: Color) {
    Column {
        Text(label, color = Neon.Muted, fontSize = 12.sp, maxLines = 1)
        Text(value, color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun Banner(onKeepGoing: () -> Unit) {
    GlassCard(Neon.Violet, Modifier.fillMaxWidth(), padding = PaddingValues(0.dp), onClick = onKeepGoing) {
        Box(Modifier.fillMaxWidth()) {
            MountainScene(Modifier.matchParentSize(), figure = true)
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to Neon.Glass, 0.55f to Neon.Glass.copy(alpha = 0.6f), 1f to Color.Transparent)))
            Row(Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.EmojiEvents, null, tint = Neon.Gold, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Small Steps. Big Change.", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp)
                    Text("You're on the right path!", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                }
                Spacer(Modifier.width(6.dp))
                GradientButton("Keep Going", compact = true, onClick = onKeepGoing)
            }
        }
    }
}
