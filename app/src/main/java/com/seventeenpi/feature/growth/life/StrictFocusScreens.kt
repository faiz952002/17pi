package com.seventeenpi.feature.growth.life

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.core.common.FocusMode
import com.seventeenpi.data.db.ActivityKind
import com.seventeenpi.engine.StrictFocus
import com.seventeenpi.engine.growth.Week
import com.seventeenpi.ui.components.GradientButton
import com.seventeenpi.ui.components.Neon
import com.seventeenpi.ui.i18n.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Saves a finished (or stopped) session to the focus log once. */
internal fun settleStrict(ctx: android.content.Context, vm: LifeViewModel, early: Boolean = false) {
    FocusMode.settle(ctx, early)?.let { (label, min) -> com.seventeenpi.core.common.FocusSound.stop(); if (min > 0) vm.log(ActivityKind.FOCUS, min, label) }
}

private fun launchable(ctx: android.content.Context): List<Pair<String, String>> {
    val pm = ctx.packageManager
    return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }.distinctBy { it.first }
        .filter { com.seventeenpi.engine.AppBlockRules.canBlock(it.first, ctx.packageName) }.sortedBy { it.second.lowercase() }
}

/** 3. Strict focus session: subject, length, only allowed apps; stopping early in strict mode needs a typed phrase. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StrictFocus(d: LifeData, vm: LifeViewModel) {
    val ctx = LocalContext.current
    remember { FocusMode.load(ctx) }
    val s by FocusMode.state.collectAsState()
    var subject by rememberSaveable { mutableStateOf(s.subject.ifBlank { StrictFocus.SUBJECTS[0] }) }
    var custom by rememberSaveable { mutableStateOf("") }
    var length by rememberSaveable { mutableIntStateOf(45) }
    var strict by rememberSaveable { mutableStateOf(true) }
    var apps by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var allowed by remember { mutableStateOf(s.allowed) }
    var chooseAllowed by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        val list = withContext(Dispatchers.IO) { launchable(ctx) }
        apps = list
        if (allowed == null) allowed = StrictFocus.suggestedAllowed(list.map { it.first })
    }
    val running = s.sessionOn(now)
    LaunchedEffect(s.session) { while (s.session) { now = System.currentTimeMillis(); if (s.untilMs <= now) { settleStrict(ctx, vm); break }; delay(500) } }
    LaunchedEffect(Unit) { settleStrict(ctx, vm) }
    Card(Neon.Rose) {
        H("Strict focus session")
        if (running) {
            val left = ((s.untilMs - now) / 1000).coerceAtLeast(0)
            Small(if (s.strict) "Strict · only allowed apps open" else "Distracting apps paused")
            Body(s.subject)
            Text("%02d:%02d".format(left / 60, left % 60), color = Neon.Rose, fontSize = 52.sp, fontWeight = FontWeight.Bold)
            Small("You can leave this screen: the session keeps going and is saved when it ends.")
            FocusSoundPicker(Neon.Rose)
            TextAction(if (s.strict) "Stop early…" else "Stop and save", Neon.Muted) { if (s.strict) asking = true else settleStrict(ctx, vm, early = true) }
        } else {
            Small("Pick a subject")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StrictFocus.SUBJECTS.forEach { t -> Pill(t, custom.isBlank() && subject == t, Neon.Rose) { subject = t; custom = "" } }
            }
            Field(custom, "Or type your own (e.g. Physics)", { custom = it.take(30) })
            Small("Length")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StrictFocus.LENGTHS.forEach { m -> Pill(if (m < 60) "$m min" else "${m / 60} h" + if (m % 60 != 0) " ${m % 60}" else "", length == m, Neon.Rose) { length = m } }
            }
            Tick("Strict: only allowed apps open, stopping early needs a typed phrase", strict) { strict = it }
            if (strict) Row { TextAction("Allowed apps (${allowed?.size ?: 0})") { chooseAllowed = true } }
            FocusSoundPicker(Neon.Rose)
            Small("Phone, Settings and 17π always open. Needs the 17π blocker on in Accessibility settings (Protection → Apps, Shorts and Reels).")
            GradientButton("Start ${length} min · ${StrictFocus.clean(custom.ifBlank { subject })}") {
                val list = apps ?: return@GradientButton
                val block = if (strict) StrictFocus.blockSet(list.map { it.first }, allowed ?: emptySet(), ctx.packageName) else FocusMode.load(ctx).apps
                allowed?.let { FocusMode.setAllowed(ctx, it) }
                FocusMode.startSession(ctx, length, custom.ifBlank { subject }, strict, block)
                now = System.currentTimeMillis()
            }
        }
    }
    val from = Week.start(d.today)
    val week = StrictFocus.bySubject(d.activities.filter { it.day >= from && it.kind == ActivityKind.FOCUS.name }.map { it.label to it.minutes })
    Card {
        H("This week · by subject")
        if (week.isEmpty()) Small("No strict sessions yet this week.")
        else { val top = week.first().second; week.take(8).forEach { (sub, m) -> Small("$sub · $m min", Neon.Text); Bar(m * 100 / top, Neon.Rose) } }
    }
    if (asking) {
        var typed by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text("Stop early?") },
            text = { androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Body("To stop, type: ${StrictFocus.STOP_PHRASE}")
                Field(typed, "Type here", { typed = it })
            } },
            confirmButton = { TextButton(enabled = StrictFocus.canStop(true, typed), onClick = { asking = false; settleStrict(ctx, vm, early = true) }) { Text("Stop") } },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("Keep going") } },
        )
    }
    if (chooseAllowed) {
        var chosen by remember { mutableStateOf(allowed ?: emptySet()) }
        AlertDialog(
            onDismissRequest = { chooseAllowed = false },
            title = { Text("Apps allowed in strict mode") },
            text = { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.androidxScroll()) {
                val list = apps
                if (list == null) Text("Loading…") else list.forEach { (pkg, label) -> Tick(label, pkg in chosen) { on -> chosen = if (on) chosen + pkg else chosen - pkg } }
            } },
            confirmButton = { TextButton(onClick = { allowed = chosen; FocusMode.setAllowed(ctx, chosen); chooseAllowed = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { chooseAllowed = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun androidx.compose.ui.Modifier.androidxScroll(): androidx.compose.ui.Modifier =
    this.heightIn(max = 420.dp).verticalScroll(rememberScrollState())

/** 4. Focus sound picker: made by the app itself, so there is nothing to download or license. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FocusSoundPicker(accent: androidx.compose.ui.graphics.Color = Neon.Cyan) {
    val ctx = LocalContext.current
    val playing by com.seventeenpi.core.common.FocusSound.playing.collectAsState()
    var vol by remember { mutableStateOf(com.seventeenpi.core.common.FocusSound.volume()) }
    Small("Focus sound")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Pill("Off", playing == null, accent) { com.seventeenpi.core.common.FocusSound.stop() }
        com.seventeenpi.engine.FocusNoise.Kind.entries.forEach { k ->
            Pill(k.label, playing == k, accent) { com.seventeenpi.core.common.FocusSound.play(ctx, k) }
        }
    }
    if (playing != null) androidx.compose.material3.Slider(value = vol, onValueChange = { vol = it; com.seventeenpi.core.common.FocusSound.setVolume(it) })
}
