package com.seventeenpi.feature.protection

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.seventeenpi.engine.BlockSchedule
import com.seventeenpi.engine.ShortForm
import com.seventeenpi.feature.dashboard.ProtectionUiState
import com.seventeenpi.feature.dashboard.ProtectionViewModel
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.PrimaryButton
import com.seventeenpi.ui.components.SecondaryButton
import com.seventeenpi.ui.components.ToggleRow

private val DAY_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private const val YT = "com.google.android.youtube"
private const val IG = "com.instagram.android"

private fun daysText(days: Set<Int>) = when (days) {
    (1..7).toSet() -> "Every day"
    (1..5).toSet() -> "Mon–Fri"
    setOf(6, 7) -> "Sat–Sun"
    else -> days.sorted().joinToString(" ") { DAY_NAMES[it - 1] }
}

private fun whatText(s: BlockSchedule) = buildList {
    if (YT in s.apps) add("YouTube app") else if (ShortForm.YOUTUBE_SHORTS in s.shortForms) add("Shorts")
    if (IG in s.apps) add("Instagram app") else if (ShortForm.INSTAGRAM_REELS in s.shortForms) add("Reels")
}.joinToString(", ").ifEmpty { "nothing chosen" }

/** Time blocking: schedules that block Shorts, Reels or the whole YouTube / Instagram app. */
@Composable
fun ScheduleScreen(state: ProtectionUiState, vm: ProtectionViewModel, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<BlockSchedule?>(null) }
    PiScaffold("Time blocking", onBack) {
        if (!state.shortGuardOn) PiCard {
            Note("Schedules need “17π Shorts/Reels blocker” turned on in Accessibility settings (Protection → Shorts and Reels).", warn = true)
        }
        if (state.settings.schedules.isEmpty()) PiCard { Note("No schedules yet. Example: block Instagram every night 22:00–06:00.") }
        state.settings.schedules.forEach { s ->
            PiCard {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.titleMedium)
                        Text("${BlockSchedule.hhmm(s.startMin)}–${BlockSchedule.hhmm(s.endMin)} · ${daysText(s.days)}", style = MaterialTheme.typography.bodyMedium)
                        Text("Blocks: ${whatText(s)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = s.enabled, onCheckedChange = { vm.saveSchedule(s.copy(enabled = it)) })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { editing = s }) { Text("Edit") }
                    TextButton(onClick = { vm.deleteSchedule(s.id) }) { Text("Delete") }
                }
            }
        }
        PrimaryButton("Add schedule") {
            editing = BlockSchedule(System.currentTimeMillis(), "Night", 22 * 60, 6 * 60, shortForms = ShortForm.entries.toSet())
        }
        Note("A time like 22:00–06:00 runs over midnight. Same start and end = the whole day. Blocked apps go to the home screen.")
    }
    editing?.let { e -> ScheduleDialog(e, onDismiss = { editing = null }) { vm.saveSchedule(it); editing = null } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleDialog(start: BlockSchedule, onDismiss: () -> Unit, onSave: (BlockSchedule) -> Unit) {
    val ctx = LocalContext.current
    var s by remember { mutableStateOf(start) }
    fun pick(min: Int, set: (Int) -> Unit) =
        TimePickerDialog(ctx, { _, h, m -> set(h * 60 + m) }, min / 60, min % 60, true).show()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule") },
        text = {
            androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(s.name, { s = s.copy(name = it.take(40)) }, label = { Text("Name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("From ${BlockSchedule.hhmm(s.startMin)}", Modifier.weight(1f)) { pick(s.startMin) { s = s.copy(startMin = it) } }
                    SecondaryButton("To ${BlockSchedule.hhmm(s.endMin)}", Modifier.weight(1f)) { pick(s.endMin) { s = s.copy(endMin = it) } }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DAY_NAMES.forEachIndexed { i, n ->
                        val d = i + 1
                        FilterChip(selected = d in s.days, onClick = { s = s.copy(days = if (d in s.days) s.days - d else s.days + d) }, label = { Text(n) })
                    }
                }
                fun form(f: ShortForm, on: Boolean) { s = s.copy(shortForms = if (on) s.shortForms + f else s.shortForms - f) }
                fun app(p: String, on: Boolean) { s = s.copy(apps = if (on) s.apps + p else s.apps - p) }
                ToggleRow("YouTube Shorts", "", ShortForm.YOUTUBE_SHORTS in s.shortForms) { form(ShortForm.YOUTUBE_SHORTS, it) }
                ToggleRow("Instagram Reels", "", ShortForm.INSTAGRAM_REELS in s.shortForms) { form(ShortForm.INSTAGRAM_REELS, it) }
                ToggleRow("Whole YouTube app", "", YT in s.apps) { app(YT, it) }
                ToggleRow("Whole Instagram app", "", IG in s.apps) { app(IG, it) }
                if (s.days.isEmpty() || !s.blocksSomething) Note("Choose at least one day and one thing to block.", warn = true)
            }
        },
        confirmButton = {
            TextButton(enabled = s.days.isNotEmpty() && s.blocksSomething && s.name.isNotBlank(), onClick = { onSave(s) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
