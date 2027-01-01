package com.seventeenpi.feature.protection.apps

import android.graphics.Bitmap
import android.graphics.Canvas as ACanvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.seventeenpi.core.common.ScreenTime
import com.seventeenpi.engine.screentime.AppTime
import com.seventeenpi.engine.screentime.ScreenTimeMath
import com.seventeenpi.ui.components.BigNumber
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.PrimaryButton
import com.seventeenpi.ui.components.SectionLabel
import com.seventeenpi.ui.i18n.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What the screen shows, read from Android's usage records on the phone. */
data class ScreenTimeData(val access: Boolean, val today: List<AppTime>, val yesterday: Long, val week: List<Pair<String, Long>>)

/** 1. Screen time: today per app, the change from yesterday, and the last 7 days. Read on the phone; nothing is stored or sent. */
@Composable
fun ScreenTimeScreen(onBack: () -> Unit, onLimit: ((String) -> Unit)? = null) {
    val ctx = LocalContext.current
    var data by remember { mutableStateOf<ScreenTimeData?>(null) }
    val owner = LocalLifecycleOwner.current
    // read again whenever the screen comes back (after granting "Usage access" in settings)
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            data = withContext(Dispatchers.IO) {
                if (!ScreenTime.hasAccess(ctx)) ScreenTimeData(false, emptyList(), 0, emptyList())
                else {
                    val fmt = SimpleDateFormat("EEE", Locale.getDefault())
                    val week = (6 downTo 0).map { d -> fmt.format(Date(ScreenTime.dayStart(d))) to ScreenTimeMath.total(ScreenTime.day(ctx, d)) }
                    ScreenTimeData(true, ScreenTime.day(ctx, 0), week[5].second, week)
                }
            }
        }
    }
    PiScaffold("Screen time", onBack) {
        val d = data
        when {
            d == null -> Note("Reading your screen time…")
            !d.access -> {
                PiCard {
                    Text("See where your time goes", style = MaterialTheme.typography.titleMedium)
                    Text("17π can show how long each app was on screen today and this week. Android asks you to allow \"Usage access\" for this once. The numbers are read on this phone only; nothing is saved or sent.",
                        style = MaterialTheme.typography.bodyMedium)
                    PrimaryButton("Allow usage access") { runCatching { ctx.startActivity(ScreenTime.settingsIntent(ctx)) } }
                }
                Note("In the list that opens, choose 17π and turn on \"Permit usage access\", then come back.")
            }
            else -> {
                val total = ScreenTimeMath.total(d.today)
                PiCard {
                    Row(Modifier.fillMaxWidth()) {
                        BigNumber(ScreenTimeMath.label(total), "Today", Modifier.weight(1f))
                        BigNumber(ScreenTimeMath.label(d.yesterday), "Yesterday", Modifier.weight(1f))
                    }
                    val ch = ScreenTimeMath.change(total, d.yesterday)
                    if (ch != null) Text(
                        if (ch <= 0) "${-ch}% less than yesterday so far. Well done." else "$ch% more than yesterday so far.",
                        color = if (ch <= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold,
                    )
                }
                SectionLabel("Last 7 days")
                PiCard { WeekBars(d.week) }
                SectionLabel("Today by app")
                if (d.today.isEmpty()) Note("Nothing recorded yet today.")
                else PiCard {
                    val max = d.today.first().ms.coerceAtLeast(1)
                    d.today.take(15).forEach { a -> AppRow(a, max, onLimit) }
                }
                Note("Counted from Android's own usage records: the time each app was in front while the screen was on. The home screen is not counted.")
            }
        }
    }
}

@Composable
private fun WeekBars(week: List<Pair<String, Long>>) {
    val max = (week.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(60_000L)
    val bar = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
        week.forEachIndexed { i, (day, ms) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(if (ms >= 60_000) ScreenTimeMath.label(ms).replace(" ", "") else "", fontSize = 9.sp, maxLines = 1)
                Canvas(Modifier.width(18.dp).height(100.dp)) {
                    val h = size.height * (ms.toFloat() / max)
                    drawRoundRect(if (i == week.lastIndex) bar else dim, Offset(0f, size.height - h), Size(size.width, h), CornerRadius(6f, 6f))
                }
                Text(day, fontSize = 11.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun AppRow(a: AppTime, max: Long, onLimit: ((String) -> Unit)?) {
    val ctx = LocalContext.current
    val info = remember(a.pkg) {
        val pm = ctx.packageManager
        runCatching {
            val ai = pm.getApplicationInfo(a.pkg, 0)
            val dr = pm.getApplicationIcon(ai)
            val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).also { val c = ACanvas(it); dr.setBounds(0, 0, 96, 96); dr.draw(c) }
            pm.getApplicationLabel(ai).toString() to bmp.asImageBitmap()
        }.getOrElse { a.pkg to null as ImageBitmap? }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        val icon = info.second
        if (icon != null) Image(icon, null, Modifier.size(34.dp)) else Box(Modifier.size(34.dp))
        Column(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row {
                Text(info.first, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(ScreenTimeMath.label(a.ms), style = MaterialTheme.typography.titleSmall)
            }
            LinearProgressIndicator(progress = { a.ms / max.toFloat() }, modifier = Modifier.fillMaxWidth())
        }
        if (onLimit != null) androidx.compose.material3.TextButton(onClick = { onLimit(a.pkg) }) { Text("Limit") }
    }
}
