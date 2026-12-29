package com.seventeenpi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.seventeenpi.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 17π neon design (Dec 2026): navy background, glass cards with glowing coloured borders. */
object Neon {
    // Background and text follow the chosen theme (Appearance.light); accents are the same in both.
    val Bg: Color get() = if (Appearance.light) Color(0xFFF3F4FA) else Color(0xFF070A1C)
    val BgTop: Color get() = if (Appearance.light) Color(0xFFFFFFFF) else Color(0xFF0D1030)
    val Glass: Color get() = if (Appearance.light) Color(0xFFFFFFFF) else Color(0xFF111735)
    val Text: Color get() = if (Appearance.light) Color(0xFF14172E) else Color(0xFFF3F4FF)
    val Muted: Color get() = if (Appearance.light) Color(0xFF5B5F80) else Color(0xFFA7ABCF)
    /** Empty part of bars, rings and switches. */
    val Track: Color get() = if (Appearance.light) Color(0xFFE3E5F2) else com.seventeenpi.ui.components.Neon.Track
    val Purple = Color(0xFF8B5CF6)
    val Violet = Color(0xFFA855F7)
    val Blue = Color(0xFF3B82F6)
    val Cyan = Color(0xFF22D3EE)
    val Pink = Color(0xFFEC4899)
    val Rose = Color(0xFFF43F5E)
    val Green = Color(0xFF10B981)
    val Lime = Color(0xFF4ADE80)
    val Orange = Color(0xFFF59E0B)
    val Sunset = Color(0xFFFB7185)
    val Gold = Color(0xFFFBBF24)
    val Warn = Color(0xFFFBBF24)
}

private val CardShape = RoundedCornerShape(22.dp)

/** Glass card: tinted gradient, glowing border in [accent]. */
@Composable
fun GlassCard(
    accent: Color,
    modifier: Modifier = Modifier,
    tint: Color = accent,
    padding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val m = modifier
        .shadow(14.dp, CardShape, ambientColor = accent, spotColor = accent)
        .clip(CardShape)
        .background(Neon.Glass)
        .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.26f), Color.Transparent)))
        .border(BorderStroke(1.2.dp, Brush.verticalGradient(listOf(accent.copy(alpha = 0.95f), accent.copy(alpha = 0.25f)))), CardShape)
        .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
        .padding(padding)
    Column(m, content = content)
}

@Composable
fun NeonSwitch(checked: Boolean, accent: Color, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Switch(
        checked = checked, onCheckedChange = onChange, enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = accent,
            checkedBorderColor = accent,
            uncheckedThumbColor = Neon.Muted,
            uncheckedTrackColor = Neon.Track,
            uncheckedBorderColor = accent.copy(alpha = 0.6f),
        ),
    )
}

/** Pill button with a purple→blue gradient. */
@Composable
fun GradientButton(text: String, modifier: Modifier = Modifier, compact: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier
            .shadow(10.dp, CircleShape, ambientColor = Neon.Purple, spotColor = Neon.Purple)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF4C1D95), Neon.Purple, Color(0xFF6D28D9))))
            .border(1.dp, Neon.Violet.copy(alpha = 0.8f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 18.dp, vertical = if (compact) 7.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = if (compact) 13.sp else 15.sp, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Color.White, modifier = Modifier.size(if (compact) 15.dp else 18.dp))
    }
}

/** Small rounded label, e.g. "Protection Active". */
@Composable
fun NeonBadge(text: String, color: Color, icon: ImageVector? = null) {
    Row(
        Modifier.clip(CircleShape).background(color.copy(alpha = 0.18f)).border(1.dp, color.copy(alpha = 0.7f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = color, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, color = Neon.Text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

/** Ring that fills to [percent]; shows "–" when there is no value yet. */
@Composable
fun ProgressRing(percent: Int?, size: Dp = 110.dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(6.dp)) {
            val stroke = 11.dp.toPx()
            drawArc(Neon.Track, 0f, 360f, false, style = Stroke(stroke))
            val p = (percent ?: 0).coerceIn(0, 100)
            if (p > 0) drawArc(
                Brush.sweepGradient(listOf(Neon.Cyan, Neon.Lime, Neon.Green, Neon.Cyan)),
                -90f, 360f * p / 100f, false, style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Text(percent?.let { "$it%" } ?: "–", color = Neon.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

/** The 17π shield with glowing energy rings, drawn in code (no image files). */
@Composable
fun ShieldArt(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val c = Offset(w / 2, h * 0.62f)
            for (i in 0 until 3) {
                val rw = w * (0.92f - i * 0.12f)
                val rh = h * (0.30f - i * 0.04f)
                drawOval(
                    Brush.horizontalGradient(listOf(Neon.Pink, Neon.Purple, Neon.Blue, Neon.Cyan)),
                    topLeft = Offset(c.x - rw / 2, c.y - rh / 2), size = Size(rw, rh),
                    style = Stroke(width = (4 - i).dp.toPx()), alpha = 0.55f + i * 0.15f,
                )
            }
            fun shield(scale: Float): Path {
                val sw = w * 0.58f * scale
                val sh = h * 0.82f * scale
                val left = w / 2 - sw / 2
                val top = h * 0.06f + (h * 0.82f - sh) / 2
                return Path().apply {
                    moveTo(w / 2, top)
                    cubicTo(w / 2 + sw * 0.25f, top + sh * 0.08f, left + sw, top + sh * 0.10f, left + sw, top + sh * 0.12f)
                    lineTo(left + sw, top + sh * 0.45f)
                    cubicTo(left + sw, top + sh * 0.75f, w / 2 + sw * 0.15f, top + sh * 0.92f, w / 2, top + sh)
                    cubicTo(w / 2 - sw * 0.15f, top + sh * 0.92f, left, top + sh * 0.75f, left, top + sh * 0.45f)
                    lineTo(left, top + sh * 0.12f)
                    cubicTo(left, top + sh * 0.10f, w / 2 - sw * 0.25f, top + sh * 0.08f, w / 2, top)
                    close()
                }
            }
            drawPath(shield(1f), Brush.linearGradient(listOf(Neon.Cyan, Neon.Blue, Neon.Purple, Neon.Pink)))
            drawPath(shield(0.84f), Brush.verticalGradient(listOf(Color(0xFF1E2A78), Color(0xFF120B3A))))
            drawPath(shield(0.84f), Neon.Cyan.copy(alpha = 0.7f), style = Stroke(1.5.dp.toPx()))
        }
        Text("π", color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 18.dp))
    }
}

/** Sunset sky with mountain ridges, drawn in code. [figure]: a small person on the peak. */
@Composable
fun MountainScene(modifier: Modifier = Modifier, figure: Boolean = false) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF2E1065), Color(0xFF7E22CE), Neon.Sunset, Color(0xFFF97316))))
        drawCircle(Color(0xFFFDE68A).copy(alpha = 0.55f), radius = h * 0.16f, center = Offset(w * 0.72f, h * 0.55f))
        fun ridge(color: Color, peakX: Float, peakY: Float, base: Float) {
            drawPath(Path().apply {
                moveTo(0f, h * base); lineTo(w * 0.25f, h * (base - 0.12f)); lineTo(w * peakX, h * peakY)
                lineTo(w * (peakX + 0.18f), h * (base - 0.18f)); lineTo(w, h * (base - 0.05f)); lineTo(w, h); lineTo(0f, h); close()
            }, color)
        }
        ridge(Color(0xFF6B21A8).copy(alpha = 0.75f), 0.55f, 0.35f, 0.80f)
        ridge(Color(0xFF3B0764), 0.70f, 0.48f, 0.92f)
        ridge(Color(0xFF14082E), 0.62f, 0.62f, 1.02f)
        if (figure) {
            val px = w * 0.62f
            val py = h * 0.62f
            drawCircle(Color(0xFF0B0620), radius = h * 0.045f, center = Offset(px, py - h * 0.20f))
            drawRect(Color(0xFF0B0620), topLeft = Offset(px - h * 0.035f, py - h * 0.16f), size = Size(h * 0.07f, h * 0.16f))
            drawLine(Color(0xFF0B0620), Offset(px + h * 0.05f, py), Offset(px + h * 0.05f, py - h * 0.34f), 2.dp.toPx())
            drawPath(Path().apply {
                moveTo(px + h * 0.05f, py - h * 0.34f); lineTo(px + h * 0.17f, py - h * 0.30f); lineTo(px + h * 0.05f, py - h * 0.26f); close()
            }, Color(0xFF0B0620))
        }
    }
}

/** Number card: icon, value, label and a real week-over-week change (hidden when there is none). */
@Composable
fun StatCard(icon: ImageVector, iconTint: Color, value: String, label: String, change: String?, accent: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    GlassCard(accent, modifier, padding = PaddingValues(vertical = 14.dp, horizontal = 6.dp), onClick = onClick) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(30.dp))
            Text(value, color = Neon.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, color = Neon.Muted, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 14.sp, maxLines = 2)
            Text(change ?: " ", color = if (change?.startsWith("-") == true) Neon.Sunset else Neon.Lime, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    REELS("Reels", Icons.Rounded.VideoLibrary),
    STATS("Statistics", Icons.Rounded.BarChart),
    DEVELOPMENT("Development", Icons.Rounded.StarOutline),
    SETTINGS("Settings", Icons.Rounded.Tune),
}

@Composable
fun NeonBottomBar(selected: MainTab, onSelect: (MainTab) -> Unit) {
    // White rounded bar (bright design); the selected tab gets a lavender pill and a purple underline.
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(Color.White)
            .navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        for (tab in MainTab.entries) {
            val on = tab == selected
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(22.dp))
                    .background(if (on) Color(0xFFEDE7FF) else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(tab) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(tab.icon, null, tint = if (on) Color(0xFF7C3AED) else Color(0xFF4B5563), modifier = Modifier.size(26.dp))
                Text(tab.label, color = if (on) Color(0xFF7C3AED) else Color(0xFF4B5563), fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
                Spacer(Modifier.height(3.dp))
                Box(Modifier.width(28.dp).height(3.dp).clip(CircleShape).background(if (on) Color(0xFF7C3AED) else Color.Transparent))
            }
        }
    }
}

/** Full-screen navy background used by the main tabs. */
@Composable
fun NeonBackground(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Neon.BgTop, Neon.Bg, Neon.Bg)))) { content() }
}
