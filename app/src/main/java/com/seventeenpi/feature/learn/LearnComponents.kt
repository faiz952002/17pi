package com.seventeenpi.feature.learn

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.engine.learn.Block
import com.seventeenpi.engine.learn.Course
import com.seventeenpi.ui.components.Bright

fun courseIcon(key: String): ImageVector = when (key) {
    "computer" -> Icons.Rounded.Computer
    "code" -> Icons.Rounded.Code
    "ai" -> Icons.Rounded.Psychology
    "web" -> Icons.Rounded.Language
    "design" -> Icons.Rounded.Palette
    "speak" -> Icons.Rounded.RecordVoiceOver
    "chat" -> Icons.Rounded.Forum
    "mic" -> Icons.Rounded.Mic
    "book" -> Icons.AutoMirrored.Rounded.MenuBook
    "puzzle" -> Icons.Rounded.Extension
    "campaign" -> Icons.Rounded.Campaign
    "business" -> Icons.Rounded.Storefront
    "money" -> Icons.Rounded.Savings
    "handshake" -> Icons.Rounded.Handshake
    "laptop" -> Icons.Rounded.LaptopMac
    "video" -> Icons.Rounded.Movie
    "camera" -> Icons.Rounded.PhotoCamera
    "create" -> Icons.Rounded.Create
    "data" -> Icons.Rounded.QueryStats
    "leader" -> Icons.Rounded.Groups
    "spark" -> Icons.Rounded.AutoAwesome
    else -> Icons.Rounded.School
}

fun Course.accent(): Color = Color(color)

/** Original illustrated cover (drawn, not a photo): course colour, soft shapes and the course symbol. */
@Composable
fun CourseCover(course: Course, height: Dp, modifier: Modifier = Modifier, corner: Dp = 20.dp, showTitle: Boolean = false) {
    val c = course.accent()
    val dark = Color(
        red = c.red * 0.55f, green = c.green * 0.55f, blue = c.blue * 0.55f, alpha = 1f,
    )
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(corner)).background(Brush.linearGradient(listOf(c, dark)))) {
        val seed = course.id.hashCode()
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val a = ((seed ushr 3) % 40) / 100f
            drawCircle(Color.White.copy(alpha = 0.12f), radius = h * 0.75f, center = Offset(w * (0.85f - a / 2), h * 0.15f))
            drawCircle(Color.White.copy(alpha = 0.08f), radius = h * 0.45f, center = Offset(w * (0.1f + a), h * 1.05f))
            drawCircle(Color.White.copy(alpha = 0.10f), radius = h * 0.18f, center = Offset(w * 0.55f, h * (0.25f + a)))
            for (i in 0 until 5) drawCircle(Color.White.copy(alpha = 0.18f), radius = h * 0.025f, center = Offset(w * (0.08f + i * 0.06f), h * 0.12f))
        }
        Icon(courseIcon(course.icon), null, tint = Color.White.copy(alpha = 0.95f),
            modifier = Modifier.align(if (showTitle) Alignment.CenterEnd else Alignment.Center).padding(end = if (showTitle) 20.dp else 0.dp).size(height * 0.45f))
        if (showTitle) {
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp).fillMaxWidth(0.62f)) {
                Text(course.category.uppercase(), color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                Text(course.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp)
            }
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean = false, color: Color = Bright.Blue, onClick: (() -> Unit)? = null) {
    val bg = if (selected) color else Color.White.copy(alpha = 0.12f)
    Text(
        text, color = Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg)
            .let { if (onClick != null) it.combinedClickableCompat(onClick) else it }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
fun InfoChip(text: String, color: Color) {
    Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 5.dp))
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableCompat(onClick: () -> Unit) = this.combinedClickable(onClick = onClick)

@Composable
fun HorizontalRow(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) { content() }
}

/** **bold**, *italic* and `code` inside a line. */
fun inline(text: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end < 0) { append(text.substring(i)); i = text.length } else {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(text.substring(i + 2, end)) }; i = end + 2
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end < 0) { append(text.substring(i)); i = text.length } else {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x1A000000))) { append(text.substring(i + 1, end)) }; i = end + 1
                }
            }
            text[i] == '*' && i + 1 < text.length && text[i + 1] != ' ' -> {
                val end = text.indexOf('*', i + 1)
                if (end < 0) { append(text[i]); i++ } else {
                    withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) { append(text.substring(i + 1, end)) }; i = end + 1
                }
            }
            else -> { append(text[i]); i++ }
        }
    }
}

/** Book page colours: warm paper, dark ink (easy to read for a long time). */
object Paper {
    val Page = Color(0xFFFFFCF5)
    val Ink = Color(0xFF1F2328)
    val Muted = Color(0xFF59636E)
    val Highlight = Color(0xFFFFF0A8)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookBlock(block: Block, highlighted: Boolean, accent: Color, onLongPress: () -> Unit) {
    val m = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
        .background(if (highlighted) Paper.Highlight else Color.Transparent)
        .combinedClickable(onClick = {}, onLongClick = onLongPress, onLongClickLabel = "Highlight")
        .padding(horizontal = 4.dp, vertical = 4.dp)
    when (block) {
        is Block.Heading -> Text(inline(block.text), m.padding(top = if (block.level <= 2) 14.dp else 8.dp), color = if (block.level <= 2) accent else Paper.Ink,
            fontSize = when (block.level) { 1 -> 24.sp; 2 -> 21.sp; 3 -> 18.sp; else -> 16.sp }, fontWeight = FontWeight.Bold, lineHeight = 28.sp)
        is Block.Paragraph -> Text(inline(block.text), m, color = Paper.Ink, fontSize = 17.sp, lineHeight = 27.sp, fontFamily = FontFamily.Serif)
        is Block.Bullets -> Column(m, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            block.items.forEach { Row { Text("•  ", color = accent, fontSize = 17.sp, fontWeight = FontWeight.Bold); Text(inline(it), color = Paper.Ink, fontSize = 17.sp, lineHeight = 26.sp, fontFamily = FontFamily.Serif) } }
        }
        is Block.Numbered -> Column(m, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            block.items.forEachIndexed { i, s -> Row { Text("${i + 1}.  ", color = accent, fontSize = 17.sp, fontWeight = FontWeight.Bold); Text(inline(s), color = Paper.Ink, fontSize = 17.sp, lineHeight = 26.sp, fontFamily = FontFamily.Serif) } }
        }
        is Block.Callout -> {
            val (label, color) = when (block.kind) {
                "tip", "expert_tip" -> "Expert tip" to Color(0xFF15803D)
                "warning", "common_mistake" -> "Common mistake" to Color(0xFFB91C1C)
                "example" -> "Example" to Color(0xFF1D4ED8)
                "hindi" -> "Hindi mein" to Color(0xFF7C3AED)
                "remember" -> "Remember" to Color(0xFFB45309)
                else -> "Note" to Color(0xFF0E7490)
            }
            Column(m.clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = if (highlighted) 0.25f else 0.09f)).padding(12.dp)) {
                Text(label, color = color, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text(inline(block.text), color = Paper.Ink, fontSize = 16.sp, lineHeight = 25.sp)
            }
        }
        is Block.Table -> Column(m.clip(RoundedCornerShape(10.dp)).background(Color(0xFFF3F1EA))) {
            Row(Modifier.fillMaxWidth().background(accent.copy(alpha = 0.15f)).padding(8.dp)) {
                block.header.forEach { Text(inline(it), Modifier.weight(1f), color = Paper.Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
            }
            block.rows.forEach { r ->
                Row(Modifier.fillMaxWidth().padding(8.dp)) {
                    for (i in block.header.indices) Text(inline(r.getOrElse(i) { "" }), Modifier.weight(1f), color = Paper.Ink, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
        }
        is Block.Code -> Text(block.text, m.clip(RoundedCornerShape(10.dp)).background(Color(0xFF1E293B)).padding(12.dp)
            .horizontalScroll(rememberScrollState()), color = Color(0xFFE2E8F0), fontFamily = FontFamily.Monospace, fontSize = 14.sp, lineHeight = 20.sp, softWrap = false)
    }
}

@Composable
fun ProgressBarLine(percent: Int, color: Color, modifier: Modifier = Modifier, track: Color = Color(0x22000000)) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(track)) {
        Box(Modifier.fillMaxWidth(percent.coerceIn(0, 100) / 100f).height(8.dp).clip(RoundedCornerShape(50)).background(color))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(top = 6.dp), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun Gap(w: Dp = 0.dp, h: Dp = 0.dp) = Spacer(Modifier.width(w).height(h))
