package com.seventeenpi.feature.protection.apps

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.seventeenpi.core.common.ScreenTime
import com.seventeenpi.engine.AppLimits
import com.seventeenpi.engine.screentime.ScreenTimeMath
import com.seventeenpi.feature.dashboard.ProtectionUiState
import com.seventeenpi.feature.dashboard.ProtectionViewModel
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.PrimaryButton
import com.seventeenpi.ui.components.SectionLabel
import com.seventeenpi.ui.i18n.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class LimitApp(val pkg: String, val label: String)

/** 2. Daily app limits: minutes a day per app; at the limit the app goes to the home screen until midnight. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppLimitsScreen(state: ProtectionUiState, vm: ProtectionViewModel, onBack: () -> Unit, preselect: String? = null) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<LimitApp>?>(null) }
    var used by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var access by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(preselect) }
    var minutes by remember { mutableStateOf(30) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val launcher = runCatching { pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName }.getOrNull()
            apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { LimitApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }.distinctBy { it.pkg }
                .filter { AppLimits.canLimit(it.pkg, ctx.packageName, launcher) }.sortedBy { it.label.lowercase() }
            access = ScreenTime.hasAccess(ctx)
            used = ScreenTime.day(ctx, 0).associate { it.pkg to it.ms }
        }
    }
    val label = { pkg: String -> apps?.firstOrNull { it.pkg == pkg }?.label ?: pkg }
    PiScaffold("App limits", onBack) {
        if (!state.shortGuardOn) PiCard { Note("Needs “17π Shorts/Reels blocker” turned on in Accessibility settings (Protection → Apps, Shorts and Reels).", warn = true) }
        if (!access) PiCard {
            Note("Limits need \"Usage access\" so 17π can count each app's minutes today (read on this phone only).", warn = true)
            PrimaryButton("Allow usage access") { runCatching { ctx.startActivity(ScreenTime.settingsIntent(ctx)) } }
        }
        val limits = state.settings.appLimits
        if (limits.isNotEmpty()) {
            SectionLabel("Your limits")
            PiCard {
                limits.forEach { (pkg, min) ->
                    val u = used[pkg] ?: 0L
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(label(pkg), style = MaterialTheme.typography.bodyLarge)
                            Text("${ScreenTimeMath.label(u)} of $min min used today" + if (AppLimits.isOver(u, min)) " · limit reached" else "",
                                style = MaterialTheme.typography.bodySmall, color = if (AppLimits.isOver(u, min)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { picked = pkg; minutes = min }) { Text("Change") }
                        TextButton(onClick = { vm.setAppLimit(pkg, null) }) { Text("Remove") }
                    }
                }
            }
        }
        SectionLabel(if (picked == null) "Add a limit" else "Limit for ${label(picked!!)}")
        PiCard {
            Text("Minutes a day", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLimits.CHOICES.forEach { m -> FilterChip(selected = minutes == m, onClick = { minutes = m }, label = { Text(if (m < 60) "$m min" else "${m / 60} h" + if (m % 60 != 0) " ${m % 60} min" else "") }) }
            }
            val p = picked
            if (p != null) PrimaryButton("Save: ${label(p)} · $minutes min a day") { vm.setAppLimit(p, minutes); picked = null }
            else Note("Choose an app below.")
            Note("When an app has used its minutes today, it goes to the home screen until midnight. Phone, Settings and 17π are never limited.")
        }
        val list = apps
        if (list == null) PiCard { Note("Loading apps…") } else {
            OutlinedTextField(query, { query = it }, label = { Text("Search apps") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            PiCard {
                list.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }.take(80).forEach { a ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.label, style = MaterialTheme.typography.bodyLarge)
                            Text(ScreenTimeMath.label(used[a.pkg] ?: 0L) + " today" + (limits[a.pkg]?.let { " · limit $it min" } ?: ""), style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { picked = a.pkg; minutes = limits[a.pkg] ?: minutes }) { Text(if (picked == a.pkg) "Chosen" else "Choose") }
                    }
                }
            }
        }
    }
}
