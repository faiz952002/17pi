package com.seventeenpi.feature.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.seventeenpi.core.ai.ModelStatus
import com.seventeenpi.ui.components.BigNumber
import com.seventeenpi.ui.components.Divider
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiLogo
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.SectionLabel
import com.seventeenpi.ui.components.Status
import com.seventeenpi.ui.components.StatusRow
import com.seventeenpi.ui.theme.PiColors
import java.text.DateFormat
import java.util.Date

data class DashboardNav(
    val activation: () -> Unit,
    val aiStatus: () -> Unit,
    val websites: () -> Unit,
    val statistics: () -> Unit,
    val device: () -> Unit,
    val permissions: () -> Unit,
    val media: () -> Unit,
    val settings: () -> Unit,
)

/** 5. Main dashboard. Every value is read from real state; zero is shown as zero. */
@Composable
fun DashboardScreen(state: ProtectionUiState, nav: DashboardNav) {
    PiScaffold(
        title = "",
        actions = { IconButton(onClick = nav.settings) { Icon(Icons.Outlined.Settings, "Settings") } },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PiLogo(44.dp)
            Spacer(Modifier.width(10.dp))
            Text("17π", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        }

        HeroStatus(state, nav.activation)

        PiCard(onClick = nav.statistics) {
            Row(Modifier.fillMaxWidth()) {
                BigNumber(state.totals.blocked.toString(), "Blocked", Modifier.weight(1f))
                BigNumber(state.totals.blurred.toString(), "Blurred", Modifier.weight(1f))
                BigNumber(state.today.toString(), "Today", Modifier.weight(1f))
            }
        }

        SectionLabel("Protection layers")
        PiCard {
            StatusRow(
                "Website protection",
                when {
                    state.vpnRunning -> "On · ${state.blocklistSize} domains" + if (state.settings.safeSearch) " · Safe Search" else ""
                    state.settings.websiteProtection -> "Switched on but not running — tap to fix"
                    else -> "Off"
                },
                when {
                    state.vpnRunning -> Status.ON
                    state.settings.websiteProtection -> Status.WARN
                    else -> Status.OFF
                },
                Icons.Outlined.Language, nav.websites,
            )
            Divider()
            StatusRow(
                "Screen Guard",
                if (state.screenRunning) "Analysing screen on this device" else "Off",
                if (state.screenRunning) Status.ON else Status.OFF,
                Icons.Outlined.Shield, nav.activation,
            )
            Divider()
            StatusRow(
                "AI engine",
                when (val m = state.model) {
                    is ModelStatus.Ready -> "Ready · on-device"
                    ModelStatus.NotInstalled -> "Model not installed"
                    is ModelStatus.Failed -> "Error: ${m.message}"
                },
                if (state.model is ModelStatus.Ready) Status.ON else Status.WARN,
                Icons.Outlined.Memory, nav.aiStatus,
            )
            Divider()
            StatusRow(
                "Media scan",
                state.lastScanAt?.let { "Last scan " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)) }
                    ?: "No scans yet",
                null, Icons.Outlined.PhotoLibrary, nav.media,
            )
        }

        SectionLabel("This device")
        PiCard {
            val granted = state.permissions.count { it.granted && !it.perSession }
            val total = state.permissions.count { !it.perSession }
            StatusRow(
                "Permissions", "$granted of $total granted",
                if (granted == total) Status.ON else Status.WARN,
                Icons.Outlined.VerifiedUser, nav.permissions,
            )
            Divider()
            val deviceWarn = state.device?.privateDnsActive == true || state.device?.anotherVpnActive == true || !state.batteryUnrestricted
            StatusRow(
                "Device status",
                state.device?.let { "${it.manufacturer} ${it.model} · Android ${it.androidVersion}" } ?: "Checking…",
                if (deviceWarn) Status.WARN else Status.ON,
                Icons.Outlined.PhoneAndroid, nav.device,
            )
            Divider()
            StatusRow("Statistics", "Details by protection layer", null, Icons.Outlined.BarChart, nav.statistics)
        }
    }
}

@Composable
private fun HeroStatus(state: ProtectionUiState, onClick: () -> Unit) {
    val on = state.anyProtectionActive
    val bg by animateColorAsState(if (on) PiColors.Green else MaterialTheme.colorScheme.surface, tween(500), label = "hero")
    val fg = if (on) Color.White else MaterialTheme.colorScheme.onSurface
    PiCard(onClick = onClick, padding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        Box(Modifier.fillMaxWidth().background(bg).padding(22.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(12.dp).clip(RoundedCornerShape(6.dp))
                            .background(if (on) Color(0xFFBFF0D2) else PiColors.Off),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (on) "PROTECTION ON" else "PROTECTION OFF", style = MaterialTheme.typography.labelMedium, color = fg)
                }
                Text(
                    if (on) "You're protected" else "Protection is off",
                    style = MaterialTheme.typography.headlineSmall, color = fg,
                )
                Text(
                    if (on) "Active layers are listed below. Coverage depends on what Android allows for each app."
                    else "Tap to choose which protection layers to switch on.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (on) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
