package com.seventeenpi.feature.growth.life

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.seventeenpi.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.ui.components.GlassCard
import com.seventeenpi.ui.components.Neon
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun Card(accent: Color = Neon.Purple, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    GlassCard(accent, Modifier.fillMaxWidth(), onClick = onClick) { Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content) }

@Composable internal fun H(text: String) = Text(text, color = Neon.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
@Composable internal fun Body(text: String, color: Color = Neon.Text) = Text(text, color = color, fontSize = 15.sp, lineHeight = 21.sp)
@Composable internal fun Small(text: String, color: Color = Neon.Muted) = Text(text, color = color, fontSize = 13.sp, lineHeight = 18.sp)

@Composable
internal fun Field(value: String, label: String, onValue: (String) -> Unit, single: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth()) =
    OutlinedTextField(
        value, onValue, modifier, label = { Text(label) }, singleLine = single, minLines = if (single) 1 else 3,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Neon.Text, unfocusedTextColor = Neon.Text, focusedBorderColor = Neon.Violet,
            unfocusedBorderColor = Neon.Muted, focusedLabelColor = Neon.Violet, unfocusedLabelColor = Neon.Muted, cursorColor = Neon.Violet,
        ),
    )

@Composable
internal fun Pill(text: String, selected: Boolean, color: Color = Neon.Purple, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(if (selected) color else color.copy(alpha = 0.14f)).border(1.dp, color.copy(alpha = 0.7f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
    ) { Text(text, color = if (selected) Color.White else Neon.Text, fontSize = 13.sp) }
}

/** A row of tabs that scrolls sideways on narrow screens. */
@Composable
internal fun Tabs(labels: List<String>, selected: Int, color: Color, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { i, t -> Pill(t, selected == i, color) { onSelect(i) } }
    }
}

@Composable
internal fun TextAction(text: String, color: Color = Neon.Cyan, onClick: () -> Unit) =
    Text(text, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick).padding(8.dp))

/** A row with a round check, a title and optional trailing text. */
@Composable
internal fun CheckRow(title: String, checked: Boolean, sub: String? = null, color: Color = Neon.Green, trailing: @Composable () -> Unit = {}, onCheck: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Checkbox) { onCheck(!checked) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, if (checked) "Done" else "Not done", tint = if (checked) color else Neon.Muted, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Neon.Text, fontSize = 15.sp, textDecoration = if (checked) TextDecoration.LineThrough else null)
            if (sub != null) Small(sub)
        }
        trailing()
    }
}

@Composable
internal fun Tick(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onChange(!checked) }) {
        Checkbox(checked, onChange, colors = CheckboxDefaults.colors(checkedColor = Neon.Purple, uncheckedColor = Neon.Muted))
        Body(label)
    }
}

/** A horizontal progress bar 0..100. */
@Composable
internal fun Bar(percent: Int, color: Color = Neon.Green, modifier: Modifier = Modifier.fillMaxWidth()) {
    Box(modifier.height(9.dp).clip(CircleShape).background(com.seventeenpi.ui.components.Neon.Track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(percent.coerceIn(0, 100) / 100f).clip(CircleShape).background(color))
    }
}

/** Bars for a list of (label, value). */
@Composable
internal fun Bars(values: List<Pair<String, Int>>, color: Color, unit: String = "") {
    val max = (values.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        values.forEach { (label, v) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (v > 0) "$v$unit" else "", color = Neon.Muted, fontSize = 9.sp, maxLines = 1)
                Box(Modifier.fillMaxWidth().height((80f * v / max).dp.coerceAtLeast(2.dp)).clip(RoundedCornerShape(4.dp)).background(color))
                Text(label, color = Neon.Muted, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun Stat(value: String, label: String, color: Color = Neon.Text, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Small(label)
    }
}

@Composable
internal fun MessageLine(vm: LifeViewModel) {
    val m by vm.message.collectAsState()
    m?.let {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Neon.Purple.copy(alpha = 0.25f)).padding(12.dp)) { Body(it) }
        LaunchedEffect(it) { kotlinx.coroutines.delay(3500); vm.consumeMessage() }
    }
}

internal fun dayLabel(day: Long, today: Long): String = when (day) {
    today -> "Today"; today + 1 -> "Tomorrow"; today - 1 -> "Yesterday"
    else -> LocalDate.ofEpochDay(day).let { "${it.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${it.dayOfMonth} ${it.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}" }
}
internal fun shortDay(day: Long) = LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2)
internal fun hhmm(min: Int) = "%02d:%02d".format(min / 60, min % 60)

internal fun pickDate(ctx: Context, start: Long, set: (Long) -> Unit) {
    val d = LocalDate.ofEpochDay(start)
    DatePickerDialog(ctx, { _, y, m, dd -> set(LocalDate.of(y, m + 1, dd).toEpochDay()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
}
internal fun pickTime(ctx: Context, start: Int, set: (Int) -> Unit) =
    TimePickerDialog(ctx, { _, h, m -> set(h * 60 + m) }, start / 60, start % 60, true).show()

/** Reads text aloud with the phone's own text-to-speech (offline voices where installed). */
@Composable
internal fun rememberSpeaker(): (String?) -> Unit {
    val ctx = LocalContext.current
    val tts = remember { arrayOfNulls<TextToSpeech>(1) }
    DisposableEffect(Unit) {
        tts[0] = TextToSpeech(ctx.applicationContext) { status -> if (status == TextToSpeech.SUCCESS) tts[0]?.setSpeechRate(0.9f) }
        onDispose { tts[0]?.stop(); tts[0]?.shutdown() }
    }
    return { text -> if (text == null) tts[0]?.stop() else tts[0]?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "17pi") }
}
