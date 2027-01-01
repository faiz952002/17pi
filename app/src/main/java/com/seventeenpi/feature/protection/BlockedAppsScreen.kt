package com.seventeenpi.feature.protection

import android.content.Intent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import com.seventeenpi.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.seventeenpi.engine.AppBlockRules
import com.seventeenpi.feature.dashboard.ProtectionUiState
import com.seventeenpi.feature.dashboard.ProtectionViewModel
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.SectionLabel
import com.seventeenpi.ui.components.ToggleRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class AppEntry(val pkg: String, val label: String)

/** Block apps: launchable apps on this phone with a switch each. Phone, Settings, the launcher and 17π cannot be blocked. */
@Composable
fun BlockedAppsScreen(state: ProtectionUiState, vm: ProtectionViewModel, onBack: () -> Unit, onLimits: () -> Unit = {}) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val launcher = runCatching { pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName }.getOrNull()
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { AppEntry(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
                .distinctBy { it.pkg }
                .filter { AppBlockRules.canBlock(it.pkg, ctx.packageName, launcher) }
                .sortedBy { it.label.lowercase() }
        }
    }
    PiScaffold("Block apps", onBack) {
        if (!state.shortGuardOn) PiCard {
            Note("Needs “17π Shorts/Reels blocker” turned on in Accessibility settings (Protection → Apps, Shorts and Reels).", warn = true)
        }
        PiCard(onClick = onLimits) {
            Text("Daily app limits", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            Note("Minutes a day per app, e.g. Instagram 30 min. Then it goes home until midnight.")
        }
        BlockScreenCard(state, vm)
        BrowserCard(state, vm)
        PiCard {
            Note("A blocked app goes straight to the home screen when opened. Phone, Settings and 17π cannot be blocked, so you can always change this.")
            OutlinedTextField(query, { query = it }, label = { Text("Search apps") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        val list = apps
        if (list == null) PiCard { Note("Loading apps…") } else {
            val blocked = state.settings.blockedApps
            val shown = list.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }
            val (on, off) = shown.partition { it.pkg in blocked }
            if (on.isNotEmpty()) {
                SectionLabel("Blocked")
                PiCard { on.forEach { a -> ToggleRow(a.label, a.pkg, true) { vm.setAppBlocked(a.pkg, it) } } }
            }
            SectionLabel("Apps")
            PiCard { off.forEach { a -> ToggleRow(a.label, a.pkg, false) { vm.setAppBlocked(a.pkg, it) } } }
        }
    }
}

/** "Block other browsers": keep one browser (where 17π's website protection is known to work), block the rest. */
@Composable
private fun BrowserCard(state: ProtectionUiState, vm: ProtectionViewModel) {
    val ctx = LocalContext.current
    var browsers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(Unit) { browsers = withContext(Dispatchers.IO) { com.seventeenpi.feature.protection.apps.Browsers.installed(ctx) } }
    val allowed = state.settings.allowedBrowser?.takeIf { it in browsers } ?: com.seventeenpi.feature.protection.apps.Browsers.suggested(ctx, browsers)
    SectionLabel("Browsers")
    PiCard {
        ToggleRow(
            "Block other browsers",
            "Some browsers (UC, Opera, Tor and others) have their own VPN or secure DNS that can get past website protection. Keep one browser, block the rest.",
            state.settings.blockOtherBrowsers && allowed != null,
            enabled = allowed != null,
        ) { vm.setBlockOtherBrowsers(it, allowed) }
        if (browsers.isEmpty()) Note("No browser found on this phone.")
        else {
            Note("Browser to keep:")
            browsers.entries.sortedBy { it.value.lowercase() }.forEach { (pkg, label) ->
                androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(selected = pkg == allowed, onClick = { vm.setBlockOtherBrowsers(state.settings.blockOtherBrowsers, pkg) })
                    Text(label + if (state.settings.blockOtherBrowsers && pkg != allowed) "  · blocked" else "")
                }
            }
        }
    }
}

/** Block screen: the person's own line and photo, shown when a blocked app opens. */
@Composable
private fun BlockScreenCard(state: ProtectionUiState, vm: ProtectionViewModel) {
    val ctx = LocalContext.current
    var quote by remember(state.settings.blockScreenQuote) { mutableStateOf(state.settings.blockScreenQuote.orEmpty()) }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setBlockScreenPhoto(uri)
    }
    SectionLabel("Block screen")
    PiCard {
        state.message?.let { Note(it) }
        ToggleRow("Show block screen", "When a blocked app opens, show your photo and words instead of a small message", state.settings.blockScreenOn) { vm.setBlockScreenOn(it) }
        OutlinedTextField(quote, { quote = it.take(200) }, label = { Text("Your words (empty = 17π's daily line)") }, modifier = Modifier.fillMaxWidth())
        com.seventeenpi.ui.components.SecondaryButton("Save words") { vm.setBlockScreenQuote(quote) }
        com.seventeenpi.ui.components.SecondaryButton("Choose photo") {
            picker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        com.seventeenpi.ui.components.SecondaryButton("Remove photo") { vm.setBlockScreenPhoto(null) }
        com.seventeenpi.ui.components.SecondaryButton("Preview") { com.seventeenpi.feature.protection.apps.BlockScreenActivity.show(ctx, "Preview: an app is blocked") }
        Note("The photo stays only on this phone.")
    }
}
