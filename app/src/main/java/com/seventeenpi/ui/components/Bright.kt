package com.seventeenpi.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** "Bright" 17π look (Dec 2026): deep navy page, white cards, Google-style colours. */
object Bright {
    val Navy = Color(0xFF070B24)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF111827)
    val InkMuted = Color(0xFF4B5563)
    val Blue = Color(0xFF1A73E8)
    val Red = Color(0xFFEA4335)
    val Yellow = Color(0xFFFBBC04)
    val Green = Color(0xFF34A853)
    val Purple = Color(0xFF7C3AED)
    val Orange = Color(0xFFF97316)
    val BlueTint = Color(0xFFE3EEFF)
    val RedTint = Color(0xFFFFE1E1)
    val GreenTint = Color(0xFFDDF7E6)
    val YellowTint = Color(0xFFFFF3D1)
    val PurpleTint = Color(0xFFEDE6FF)
    val Lavender = Color(0xFFEDE7FF)
}

@Composable
fun WhiteCard(
    modifier: Modifier = Modifier,
    color: Color = Bright.Card,
    padding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier.shadow(6.dp, shape).clip(shape).background(color)
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
            .padding(padding),
        content = content,
    )
}

/** Coloured rounded tile (stat cards, layer tiles). */
@Composable
fun TintTile(color: Color, modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(12.dp), onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.clip(shape).background(color)
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
            .padding(padding),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
fun ColorSwitch(checked: Boolean, color: Color, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Switch(
        checked = checked, onCheckedChange = onChange, enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedTrackColor = color, checkedThumbColor = Color.White, checkedBorderColor = color,
            uncheckedTrackColor = Color(0xFFD1D5DB), uncheckedThumbColor = Color.White, uncheckedBorderColor = Color(0xFFD1D5DB),
        ),
    )
}

@Composable
fun PillButton(text: String, color: Color = Bright.Blue, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(color).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
        if (icon != null) { Spacer(Modifier.width(6.dp)); Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
    }
}

@Composable
fun SoftPill(text: String, background: Color, textColor: Color, icon: ImageVector? = null, iconTint: Color = textColor, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(background)
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, color = textColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
    }
}

/** Navy page with soft Google-coloured shapes in the corners (decorative only). */
@Composable
fun BrightBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Bright.Navy)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            drawCircle(Bright.Blue.copy(alpha = 0.55f), radius = w * 0.45f, center = Offset(w * 0.95f, -w * 0.05f))
            drawCircle(Bright.Purple.copy(alpha = 0.55f), radius = w * 0.28f, center = Offset(w * 1.05f, w * 0.30f))
            drawCircle(Bright.Yellow.copy(alpha = 0.75f), radius = w * 0.16f, center = Offset(w * 1.02f, w * 0.55f))
            drawCircle(Bright.Red.copy(alpha = 0.6f), radius = w * 0.12f, center = Offset(w * 0.80f, w * 0.55f))
            drawCircle(Bright.Blue.copy(alpha = 0.35f), radius = w * 0.22f, center = Offset(-w * 0.08f, h * 0.70f))
        }
        content()
    }
}
