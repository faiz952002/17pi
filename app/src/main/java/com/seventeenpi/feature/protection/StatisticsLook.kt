package com.seventeenpi.feature.protection

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.R
import com.seventeenpi.data.repositories.ProtectionTotals
import com.seventeenpi.ui.i18n.Text
import com.seventeenpi.ui.theme.LightPageTheme

// The Statistics page after the owner's picture (Jan 2027): the monk by the river at the top, the three totals on a frosted
// card over the rock, then "By layer" rows, the privacy note and the blue-violet "Clear statistics" button. Lengths are taken
// from the picture (942 px wide) and scaled to the phone's width.

private val SNavy = Color(0xFF141B3D)
private val SPage = Color(0xFFE6EDFB)
private val SViolet = Color(0xFF7B2FF0)

private class S(val w: Dp) { fun px(v: Float): Dp = w * (v / 942f) }

@Composable
fun StatisticsPage(
    totals: ProtectionTotals, today: Int, onBack: () -> Unit, onClear: () -> Unit, onScreenTime: () -> Unit,
    top: @Composable ColumnScope.() -> Unit = {},
) {
    LightPageTheme {
        BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFE9F0FC), SPage, Color(0xFFDCE6FA))))) {
            val s = S(maxWidth)
            val d = LocalDensity.current
            val k = (0.92f * maxWidth.value / 392f).coerceIn(0.82f, 1f)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().aspectRatio(942f / 535f)) {
                        Image(painterResource(R.drawable.stats_bg), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                        Box(Modifier.fillMaxWidth().height(s.px(120f)).align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFFE9F0FC)))))
                    }
                    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * k)) {
                        Column(Modifier.fillMaxWidth().statusBarsPadding()) {
                            Header(s, onBack)
                            Spacer(Modifier.height(s.px(150f)))
                            Column(Modifier.padding(horizontal = s.px(42f))) { top(); Totals(s, totals, today) }
                        }
                    }
                }
                CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * k)) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = s.px(42f)).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(s.px(14f))) {
                        Spacer(Modifier.height(s.px(20f)))
                        LayerHeading(s)
                        LayerRow(s, { Disc(Icons.Rounded.Language, Brush.radialGradient(listOf(Color(0xFF5AA8FF), Color(0xFF1A5FE0)))) }, "Websites blocked", totals.websitesBlocked)
                        LayerRow(s, { Tile(Icons.Rounded.Image, Brush.linearGradient(listOf(Color(0xFF8B3DF0), Color(0xFFFF4D8D)))) }, "Media blocked", totals.mediaBlocked)
                        LayerRow(s, { Tile(Icons.Rounded.PlayArrow, Brush.verticalGradient(listOf(Color(0xFFFF4B4B), Color(0xFFD81B1B))), wide = true) }, "Media blurred", totals.mediaBlurred)
                        LayerRow(s, { ShieldIcon(Brush.verticalGradient(listOf(Color(0xFF3DDC6E), Color(0xFF12A04A))), Icons.Rounded.Check) }, "Screen Guard blocked", totals.screenBlocked)
                        LayerRow(s, { EyeOff() }, "Screen Guard blurred", totals.screenBlurred)
                        LayerRow(s, { Disc(Icons.Rounded.Schedule, Brush.radialGradient(listOf(Color(0xFF3FD6C6), Color(0xFF0E9C8E)))) }, "Screen time", null, onScreenTime)
                        InfoCard(s)
                        ClearButton(s, onClear)
                        Spacer(Modifier.height(s.px(30f)))
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(s: S, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = s.px(46f), top = s.px(44f)), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(s.px(86f).coerceAtLeast(44.dp)).shadow(6.dp, CircleShape).clip(CircleShape).background(Color.White.copy(alpha = 0.92f))
                .clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = SNavy, modifier = Modifier.size(26.dp)) }
        Spacer(Modifier.width(s.px(40f)))
        Canvas(Modifier.size(s.px(62f))) {   // three bars: orange, green, blue
            val bw = size.width * 0.26f; val gap = (size.width - 3 * bw) / 2
            listOf(0.45f to listOf(Color(0xFFFFB13D), Color(0xFFFF7A1A)), 0.7f to listOf(Color(0xFF6BE08A), Color(0xFF1FAE4B)), 1f to listOf(Color(0xFF5AA8FF), Color(0xFF1A5FE0)))
                .forEachIndexed { i, (h, c) ->
                    val x = i * (bw + gap)
                    drawRoundRect(Brush.verticalGradient(c, startY = size.height * (1 - h), endY = size.height), Offset(x, size.height * (1 - h)), Size(bw, size.height * h), CornerRadius(bw * 0.3f))
                }
        }
        Spacer(Modifier.width(s.px(24f)))
        Text("Statistics", color = SNavy, fontSize = 27.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun Glass(s: S, modifier: Modifier = Modifier, radius: Float = 60f, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(s.px(radius))
    Box(
        modifier.fillMaxWidth().shadow(10.dp, shape, ambientColor = Color(0x332A4BA0), spotColor = Color(0x332A4BA0)).clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.86f), Color(0xFFEFF3FD).copy(alpha = 0.8f))))
            .border(1.5.dp, Color.White, shape),
    ) { content() }
}

@Composable
private fun Totals(s: S, t: ProtectionTotals, today: Int) {
    Glass(s) {
        Row(Modifier.fillMaxWidth().padding(vertical = s.px(22f)), verticalAlignment = Alignment.CenterVertically) {
            Total(Modifier.weight(1f), t.blocked, "Blocked") { ShieldIcon(Brush.verticalGradient(listOf(Color(0xFF4A9BFF), Color(0xFF1749C9))), null, 30.dp) }
            Box(Modifier.width(1.5.dp).height(s.px(120f)).background(Color(0xFF9DB0DA)))
            Total(Modifier.weight(1f), t.blurred, "Blurred") {
                Canvas(Modifier.size(30.dp)) {
                    val p = Path().apply { moveTo(size.width * 0.18f, size.height * 0.06f); lineTo(size.width * 0.95f, size.height * 0.5f); lineTo(size.width * 0.18f, size.height * 0.94f); close() }
                    drawPath(p, Brush.linearGradient(listOf(Color(0xFFB57BFF), Color(0xFF6A1FD1)), Offset.Zero, Offset(size.width, size.height)))
                }
            }
            Box(Modifier.width(1.5.dp).height(s.px(120f)).background(Color(0xFF9DB0DA)))
            Total(Modifier.weight(1f), today, "Today") { Calendar() }
        }
    }
}

@Composable
private fun Total(modifier: Modifier, value: Int, label: String, icon: @Composable () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        icon()
        Text(value.toString(), color = SNavy, fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
        Text(label, color = SNavy, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
private fun ShieldIcon(fill: Brush, mark: ImageVector?, size: Dp = 32.dp) {
    Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = this.size.width; val h = this.size.height
            val p = Path().apply {
                moveTo(w * 0.5f, 0f); lineTo(w * 0.93f, h * 0.15f); lineTo(w * 0.9f, h * 0.55f)
                quadraticTo(w * 0.8f, h * 0.86f, w * 0.5f, h); quadraticTo(w * 0.2f, h * 0.86f, w * 0.1f, h * 0.55f); lineTo(w * 0.07f, h * 0.15f); close()
            }
            drawPath(p, fill)
            if (mark == null) {   // the "blocked" ring with its slash
                val r = w * 0.2f; val c = Offset(w * 0.5f, h * 0.48f)
                drawCircle(Color.White, r, c, style = Stroke(w * 0.07f))
                drawLine(Color.White, Offset(c.x - r * 0.75f, c.y + r * 0.75f), Offset(c.x + r * 0.75f, c.y - r * 0.75f), w * 0.07f, StrokeCap.Round)
            }
        }
        if (mark != null) Icon(mark, null, tint = Color.White, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
private fun Calendar() {
    Canvas(Modifier.size(30.dp)) {
        val w = size.width; val h = size.height
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFB347), Color(0xFFFF7A1A))), Offset(0f, h * 0.1f), Size(w, h * 0.9f), CornerRadius(w * 0.16f))
        drawRoundRect(Color(0xFFFF6A00), Offset(0f, h * 0.1f), Size(w, h * 0.26f), CornerRadius(w * 0.16f))
        listOf(0.3f, 0.7f).forEach { x -> drawLine(Color(0xFFFF6A00), Offset(w * x, 0f), Offset(w * x, h * 0.2f), w * 0.09f, StrokeCap.Round) }
        for (r in 0..1) for (c in 0..2) drawRoundRect(Color.White, Offset(w * (0.2f + c * 0.22f), h * (0.48f + r * 0.2f)), Size(w * 0.14f, h * 0.12f), CornerRadius(w * 0.03f))
    }
}

@Composable
private fun LayerHeading(s: S) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(s.px(64f))) {   // three stacked layers: blue over two orange
            val w = size.width; val h = size.height
            fun layer(y: Float, c: List<Color>) {
                val p = Path().apply { moveTo(w * 0.5f, y); lineTo(w, y + h * 0.2f); lineTo(w * 0.5f, y + h * 0.4f); lineTo(0f, y + h * 0.2f); close() }
                drawPath(p, Brush.verticalGradient(c, startY = y, endY = y + h * 0.4f))
            }
            layer(h * 0.5f, listOf(Color(0xFFFFA24D), Color(0xFFF06A1A))); layer(h * 0.3f, listOf(Color(0xFFFFC04D), Color(0xFFF58A1A))); layer(h * 0.04f, listOf(Color(0xFF4FA0FF), Color(0xFF1749C9)))
        }
        Spacer(Modifier.width(s.px(26f)))
        Text("BY LAYER", color = SNavy, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Box(Modifier.padding(start = 12.dp).weight(1f).height(1.5.dp).background(Color(0xFF7D95D6)))
    }
}

@Composable
private fun LayerRow(s: S, icon: @Composable () -> Unit, label: String, value: Int?, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.fillMaxWidth().height(s.px(84f).coerceAtLeast(52.dp)).shadow(5.dp, shape, ambientColor = Color(0x222A4BA0), spotColor = Color(0x222A4BA0)).clip(shape)
            .background(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.9f), Color(0xFFEDF2FD).copy(alpha = 0.85f)))).border(1.2.dp, Color.White, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(start = s.px(50f), end = s.px(24f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(s.px(84f)), contentAlignment = Alignment.CenterStart) { icon() }
        Spacer(Modifier.width(s.px(48f)))
        Text(label, color = SNavy, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (value != null) Box(
            Modifier.size(s.px(66f).coerceAtLeast(36.dp)).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center,
        ) { Text(value.toString(), color = SNavy, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
        Spacer(Modifier.width(s.px(18f)))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = SNavy, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun Disc(icon: ImageVector, fill: Brush) {
    Box(Modifier.size(34.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
}

@Composable
private fun Tile(icon: ImageVector, fill: Brush, wide: Boolean = false) {
    Box(Modifier.size(if (wide) 38.dp else 34.dp, if (wide) 28.dp else 30.dp).clip(RoundedCornerShape(8.dp)).background(fill), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun EyeOff() {
    Box(Modifier.size(38.dp, 30.dp).clip(RoundedCornerShape(50)).background(Brush.verticalGradient(listOf(Color(0xFFFFA24D), Color(0xFFF06A1A)))), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.VisibilityOff, null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun InfoCard(s: S) {
    Glass(s, radius = 56f) {
        Row(Modifier.fillMaxWidth().padding(horizontal = s.px(50f), vertical = s.px(26f)), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFFA35BFF), Color(0xFF6A1FD1)))), contentAlignment = Alignment.Center) {
                Text("i", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(s.px(32f)))
            Box(Modifier.width(1.5.dp).height(s.px(90f)).background(Color(0xFFB5C3E6)))
            Spacer(Modifier.width(s.px(26f)))
            Text(
                "Only the time, layer and level of each action are stored — no images, file names or website names. Entries older than 90 days are deleted automatically.",
                color = SNavy, fontSize = 11.5.sp, lineHeight = 15.sp, modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ClearButton(s: S, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(Modifier.fillMaxWidth().padding(horizontal = s.px(48f))) {
        Row(
            Modifier.fillMaxWidth().height(s.px(118f).coerceAtLeast(54.dp)).shadow(12.dp, shape, ambientColor = SViolet, spotColor = SViolet).clip(shape)
                .background(Brush.horizontalGradient(listOf(Color(0xFF1E6BF5), Color(0xFF3C7CFF), Color(0xFF8A3CF0), Color(0xFFC03CF0))))
                .border(2.dp, Brush.horizontalGradient(listOf(Color(0xFF9FD0FF), Color(0xFFF0A8FF))), shape)
                .clickable(role = Role.Button, onClick = onClick).padding(horizontal = s.px(40f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.weight(0.6f))
            Icon(Icons.Rounded.Refresh, null, tint = Color.White, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(s.px(36f)))
            Text("Clear statistics", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(30.dp).fillMaxHeight())
        }
    }
}
