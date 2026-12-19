package com.seventeenpi.desktop.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.desktop.app.AppController
import com.seventeenpi.desktop.app.ModelState
import com.seventeenpi.desktop.app.ScanItem
import com.seventeenpi.desktop.app.core.Counters
import com.seventeenpi.desktop.app.core.WebStatus
import com.seventeenpi.desktop.dns.UpstreamPreset
import com.seventeenpi.engine.ProtectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

object Pi {
    val Green = Color(0xFF1F7A4D)
    val GreenDark = Color(0xFF0F4D30)
    val GreenSoft = Color(0xFFE6F2EB)
    val Surface = Color(0xFFF6F8F6)
    val Ink = Color(0xFF141E19)
    val Muted = Color(0xFF5A645F)
    val Warn = Color(0xFFB26A00)
    val Off = Color(0xFF9AA39E)
}

val PiScheme = lightColorScheme(
    primary = Pi.Green, onPrimary = Color.White, primaryContainer = Pi.GreenSoft,
    background = Pi.Surface, surface = Color.White, onSurface = Pi.Ink, onSurfaceVariant = Pi.Muted,
)

enum class Page(val title: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Filled.Home),
    WEB("Website protection", Icons.Filled.Settings),
    GUARD("Screen Guard", Icons.Filled.CheckCircle),
    MEDIA("Media scan", Icons.Filled.Search),
    PRIVACY("Privacy center", Icons.Filled.Lock),
    ABOUT("About 17π", Icons.Filled.Info),
}

@Composable
fun AppUi(c: AppController) {
    var page by remember { mutableStateOf(Page.DASHBOARD) }
    Row(Modifier.fillMaxSize().background(Pi.Surface)) {
        Sidebar(page) { page = it }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(page.title, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = Pi.Ink)
            c.startupNote?.let { Card { Note(it) } }
            when (page) {
                Page.DASHBOARD -> Dashboard(c) { page = it }
                Page.WEB -> WebsitePage(c)
                Page.GUARD -> GuardPage(c)
                Page.MEDIA -> MediaPage(c)
                Page.PRIVACY -> PrivacyPage(c)
                Page.ABOUT -> AboutPage()
            }
        }
    }
}

@Composable
private fun Sidebar(current: Page, onSelect: (Page) -> Unit) {
    Column(Modifier.width(230.dp).fillMaxHeight().background(Color.White).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 18.dp)) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Pi.Green), contentAlignment = Alignment.Center) {
                Text("π", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(10.dp))
            Text("17π", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Pi.Green)
        }
        Page.entries.forEach { p ->
            val selected = p == current
            val bg by animateColorAsState(if (selected) Pi.GreenSoft else Color.Transparent, tween(250))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(bg).clickable { onSelect(p) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(p.icon, null, tint = if (selected) Pi.Green else Pi.Muted)
                Spacer(Modifier.width(12.dp))
                Text(p.title, color = if (selected) Pi.GreenDark else Pi.Ink, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
fun Card(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable fun Note(text: String, warn: Boolean = false) = Text(text, color = if (warn) Pi.Warn else Pi.Muted, fontSize = 14.sp)

@Composable
private fun Big(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = Pi.Ink)
        Text(label, color = Pi.Muted)
    }
}

@Composable
private fun StatusLine(title: String, value: String, on: Boolean?, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Pi.Ink)
            Text(value, color = Pi.Muted, fontSize = 14.sp)
        }
        if (on != null) Box(Modifier.size(10.dp).clip(CircleShape).background(if (on) Pi.Green else Pi.Off))
    }
}

@Composable
private fun Dashboard(c: AppController, go: (Page) -> Unit) {
    val w = c.webState
    @Suppress("UNUSED_VARIABLE") val v = c.totalsVersion // re-read counters when they change
    val svc = c.serviceRunning
    val on = w.status == WebStatus.ON || svc
    val hero by animateColorAsState(if (on) Pi.Green else Color.White, tween(400))
    Surface(shape = RoundedCornerShape(20.dp), color = hero, modifier = Modifier.fillMaxWidth().clickable { go(Page.WEB) }) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (on) "PROTECTION ON" else "PROTECTION OFF", fontSize = 12.sp, color = if (on) Color.White else Pi.Muted)
            Text(if (svc) "Background protection is running" else if (on) "Website protection is running" else "Website protection is off", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else Pi.Ink)
            Text(
                if (on) "Explicit websites are blocked for every browser that uses Windows DNS." else "Click to switch it on. Needs 17π to be run as administrator.",
                color = if (on) Color.White.copy(alpha = 0.85f) else Pi.Muted,
            )
        }
    }
    Card {
        Row(Modifier.fillMaxWidth()) {
            Big((c.counters.get(Counters.WEB_BLOCKED) + w.stats.blocked + (if (svc) c.service.blocked else 0)).toString(), "Websites blocked", Modifier.weight(1f))
            Big(c.counters.get(Counters.MEDIA_BLOCKED).toString(), "Images blocked", Modifier.weight(1f))
            Big(c.counters.get(Counters.MEDIA_BLURRED).toString(), "Images blurred", Modifier.weight(1f))
        }
    }
    Card {
        StatusLine("Website protection", if (on) "On · Safe Search ${if (c.safeSearch) "on" else "off"}" else "Off", on) { go(Page.WEB) }
        HorizontalDivider()
        StatusLine("AI engine", modelText(c.model), c.model is ModelState.Ready) { go(Page.MEDIA) }
        HorizontalDivider()
        val g = c.guardStatus
        StatusLine("Screen Guard", if (g.running) "On · ${g.screens} screen(s) · ${c.counters.get(Counters.SCREEN_COVERED)} covers so far" else "Off", g.running) { go(Page.GUARD) }
    }
}

@Composable
private fun GuardPage(c: AppController) {
    val g = c.guardStatus
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Cover explicit content on screen", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Note("17π looks at your screen twice a second with the AI model on this PC. Explicit content is covered completely, suggestive content is blurred. The cover goes away by itself when the content is gone.")
            }
            Switch(
                checked = g.running, enabled = !busy && c.model is ModelState.Ready,
                onCheckedChange = { want ->
                    busy = true
                    scope.launch {
                        withContext(Dispatchers.IO) { c.setScreenGuard(want) }
                        busy = false
                    }
                },
            )
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        c.guardMessage?.let { Note(it, warn = true) }
        if (c.model !is ModelState.Ready) Note(modelText(c.model), warn = true)
        if (g.running) {
            val now = when (g.level) {
                ProtectionLevel.ALLOW -> "nothing covered"
                ProtectionLevel.BLUR -> "blurring"
                ProtectionLevel.BLOCK -> "covering explicit content"
            }
            Note("Now: $now · ${g.screens} screen(s) · ${g.framesAnalysed} frames checked · about ${g.avgFrameMs} ms per check")
            g.error?.let { Note("Last error: $it", warn = true) }
        }
    }
    Card {
        Text("What you should know", fontWeight = FontWeight.SemiBold)
        Note("• Nothing is saved: screen pictures stay in memory for the moment they are checked, are never written to disk and never leave this PC. Only the number of covers is counted.")
        Note("• While Screen Guard is on, the 17π icon is shown in the system tray.")
        Note("• Clicks pass through the cover, so you can still scroll or close what is underneath. The taskbar is never covered.")
        if (g.running && !g.excludedFromCapture) Note("• This Windows version cannot hide the cover from screen capture, so 17π briefly lifts it every 4 seconds to check again. Windows 10 (2004) or newer avoids this.", warn = true)
        if (g.running && !g.clickThrough) Note("• Clicks could not be made to pass through the cover on this PC.", warn = true)
        Note("• Limits: about a second passes before the cover appears; protected video (Netflix and similar DRM players) shows black to 17π and is not checked; the AI can make mistakes in both directions.")
    }
}

private fun modelText(m: ModelState) = when (m) {
    is ModelState.Ready -> "Ready · on this PC (ONNX Runtime, ${m.classifier.inputSize} px)"
    ModelState.Missing -> "Model not installed"
    is ModelState.Failed -> "Model failed to load: ${m.message}"
}

@Composable
private fun WebsitePage(c: AppController) {
    val w = c.webState
    val on = w.status == WebStatus.ON
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Block explicit websites", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Note("Runs a DNS filter on this PC and points Windows at it. Your original DNS settings are saved and restored when you switch it off or close 17π.")
            }
            Switch(
                checked = on, enabled = !busy,
                onCheckedChange = { want ->
                    busy = true
                    scope.launch {
                        withContext(Dispatchers.IO) { c.setWebsiteProtection(want) }
                        busy = false
                    }
                },
            )
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        w.message?.let { Note(it, warn = w.status == WebStatus.ERROR) }
        if (on) Note("This session: ${w.stats.blocked} blocked · ${w.stats.safeSearch} Safe Search · ${w.stats.forwarded} allowed · ${w.stats.failed} failed")
    }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Safe Search", fontWeight = FontWeight.SemiBold)
                Note("Google, YouTube, Bing and DuckDuckGo in strict mode. Applies the next time protection is switched on.")
            }
            Switch(checked = c.safeSearch, onCheckedChange = { c.safeSearch = it }, enabled = !on)
        }
        HorizontalDivider()
        Text("Resolver for allowed websites", fontWeight = FontWeight.SemiBold)
        UpstreamPreset.entries.forEach { u ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = c.upstream == u, onClick = { c.upstream = u }, enabled = !on)
                Text(u.label)
            }
        }
    }
    ServiceCard(c)
    Card {
        Text("What this cannot cover", fontWeight = FontWeight.SemiBold)
        Note("Browsers with their own encrypted DNS (for example Firefox DNS-over-HTTPS), VPN apps, and anyone with administrator rights who changes the settings or stops the service. The browser extension (Phase 3) narrows these gaps.")
    }
}

@Composable
private fun ServiceCard(c: AppController) {
    val s = c.service
    val running = c.serviceRunning
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun act(install: Boolean) {
        busy = true
        scope.launch {
            withContext(Dispatchers.IO) { c.setBackgroundService(install) }
            busy = false
        }
    }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Background protection (Windows service)", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Note("Keeps website protection on from the moment Windows starts, even when the 17π window is closed and before anyone signs in. Windows will ask for administrator permission.")
            }
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (running) Pi.Green else Pi.Off))
        }
        Note(
            when {
                running && s.dnsApplied -> "Running · this PC uses the 17π filter · ${s.blocked} blocked · ${s.safeSearch} Safe Search · ${s.forwarded} allowed"
                running -> "Running · ${s.message ?: "waiting for a network connection"}"
                else -> "Not running"
            },
        )
        if (running) Note("While the service runs, the switch at the top is not needed; settings above apply the next time you install it.")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = Pi.Green), onClick = { act(true) }) {
                Text(if (running) "Reinstall with current settings" else "Install and start")
            }
            OutlinedButton(enabled = !busy, onClick = { act(false) }) { Text("Remove") }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        c.serviceMessage?.let { Note(it) }
        Note("Before uninstalling 17π, press Remove here: it stops the service and restores your original DNS settings.")
    }
}

@Composable
private fun MediaPage(c: AppController) {
    val scope = rememberCoroutineScope()
    Card {
        Text("Check images on this PC", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Note("Pick images to check. They are analysed on this PC and never changed, copied or uploaded. Blurred results stay blurred, even if checked again.")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                enabled = c.model is ModelState.Ready && !c.scanning,
                colors = ButtonDefaults.buttonColors(containerColor = Pi.Green),
                onClick = {
                    val files = chooseImages()
                    if (files.isNotEmpty()) {
                        c.scanning = true
                        scope.launch {
                            withContext(Dispatchers.Default) { c.scan(files) }
                            c.scanning = false
                        }
                    }
                },
            ) { Text("Choose images…") }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = !c.strict, onClick = { c.strict = false }); Text("Standard")
                Spacer(Modifier.width(8.dp))
                RadioButton(selected = c.strict, onClick = { c.strict = true }); Text("Strict")
            }
        }
        if (c.scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (c.model !is ModelState.Ready) Note(modelText(c.model), warn = true)
    }
    c.scanned.forEach { ScanRow(it) }
}

@Composable
private fun ScanRow(item: ScanItem) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(96.dp).clip(RoundedCornerShape(14.dp)).background(if (item.level == ProtectionLevel.BLOCK) Pi.GreenDark else Pi.GreenSoft), contentAlignment = Alignment.Center) {
                when {
                    item.level == ProtectionLevel.BLOCK -> Icon(Icons.Filled.Warning, "Blocked", tint = Color.White)
                    item.preview != null -> Image(item.preview, null, contentScale = ContentScale.Crop, modifier = Modifier.size(96.dp))
                }
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(item.name, fontWeight = FontWeight.SemiBold)
                Text(
                    when (item.level) {
                        ProtectionLevel.ALLOW -> "Normal"
                        ProtectionLevel.BLUR -> "Blurred permanently"
                        ProtectionLevel.BLOCK -> "Blocked — not shown"
                        null -> item.note ?: "Could not check"
                    },
                    color = Pi.Muted,
                )
            }
        }
    }
}

private fun chooseImages(): List<File> {
    val d = FileDialog(null as Frame?, "Choose images to check", FileDialog.LOAD)
    d.isMultipleMode = true
    d.setFilenameFilter { _, name -> name.lowercase().let { n -> listOf(".jpg", ".jpeg", ".png", ".bmp", ".gif").any(n::endsWith) } }
    d.isVisible = true
    return d.files?.toList().orEmpty()
}

@Composable
private fun PrivacyPage(c: AppController) {
    var confirm by remember { mutableStateOf(false) }
    Card {
        Text("Stays on this PC", fontWeight = FontWeight.SemiBold)
        Note("AI analysis of images · counters (numbers only) · a one-way code per checked image so blurred items stay blurred — no file names · your settings.")
        Text("Leaves this PC", fontWeight = FontWeight.SemiBold)
        Note("Only allowed DNS lookups, sent to the resolver you chose. No analytics, no account, no uploads.")
        Text("Never", fontWeight = FontWeight.SemiBold)
        Note("No browsing history or website names are recorded. No screenshots are saved. Camera and microphone are never used.")
    }
    Card {
        Note("Data folder: ${com.seventeenpi.desktop.app.core.AppPaths.dataDir().absolutePath}")
        if (!confirm) {
            OutlinedButton(onClick = { confirm = true }) { Text("Delete all 17π data") }
        } else {
            Note("This switches protection off, restores DNS and erases all 17π records. Your images are not touched.", warn = true)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { c.deleteAllData(); confirm = false }, colors = ButtonDefaults.buttonColors(containerColor = Pi.Warn)) { Text("Delete") }
                OutlinedButton(onClick = { confirm = false }) { Text("Cancel") }
            }
        }
    }
}

@Composable
private fun AboutPage() {
    Card {
        Text("17π for Windows", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Note("Block explicit content. Blur inappropriate content. Keep normal internet free.")
        Note("Version ${AppInfo.VERSION} · preview (milestone 2.3)")
    }
    Card {
        Text("AI model", fontWeight = FontWeight.SemiBold)
        Note("nsfw_model by The nsfw_model Developers (github.com/GantMan/nsfw_model), MIT License, © 2020. Runs only on this PC with ONNX Runtime (MIT).")
    }
    Card {
        Text("Honest limits", fontWeight = FontWeight.SemiBold)
        Note("App-level protection. A Windows administrator can always remove it. No filter catches everything, and the AI can make mistakes in both directions.")
    }
}

object AppInfo { const val VERSION = "0.2.3" }
