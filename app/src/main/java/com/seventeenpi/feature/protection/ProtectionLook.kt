package com.seventeenpi.feature.protection

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.R
import com.seventeenpi.engine.ProtectionLock
import com.seventeenpi.feature.dashboard.ProtectionUiState
import com.seventeenpi.feature.dashboard.ProtectionViewModel
import com.seventeenpi.ui.i18n.Text
import com.seventeenpi.ui.theme.LightPageTheme

// The Protection page after the owner's picture (Dec 2026): the valley picture at the top, the title, and the
// porn-protection lock on a frosted card; the rest of the page (buddy, websites, Screen Guard, apps) follows on the same
// frosted cards. Sizes are taken from the picture (1086 px wide) and scaled to the phone's width.

private val Navy = Color(0xFF17205C)
private val Violet = Color(0xFF6A1FD1)
private val VioletDeep = Color(0xFF4C10A8)
private val Amber = Color(0xFFF5A00B)
private val PageBottom = Color(0xFFE7F0EC)

/** dp for a length measured in the picture (1086 px wide). */
private class Scale(val w: Dp) { fun px(v: Float): Dp = w * (v / 1086f) }

@Composable
fun ProtectionPage(onBack: () -> Unit, lockCard: @Composable ColumnScope.() -> Unit, rest: @Composable ColumnScope.() -> Unit) {
    LightPageTheme {
        BoxWithConstraints(Modifier.fillMaxSize().background(PageBottom)) {
            val s = Scale(maxWidth)
            val wide = maxWidth.value
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth()) {
                    // the picture, as wide as the phone, its own height; it melts into the page colour below
                    Box(Modifier.fillMaxWidth().aspectRatio(1086f / 1448f)) {
                        Image(painterResource(R.drawable.protect_bg), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                        Box(Modifier.fillMaxWidth().height(s.px(260f)).align(Alignment.BottomCenter)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, PageBottom))))
                    }
                    // the picture's text is small next to the card: the same proportion on every phone width
                    val d = LocalDensity.current
                    val k = (0.8f * wide / 392f).coerceIn(0.68f, 0.95f)
                    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * k)) {
                        Column(Modifier.fillMaxWidth().statusBarsPadding()) {
                            Header(s, onBack)
                            Column(Modifier.padding(start = s.px(178f), end = s.px(181f), top = s.px(40f))) { lockCard() }
                            Footer(s)
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rest()
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun Header(s: Scale, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = s.px(70f), top = s.px(30f)), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(s.px(100f).coerceAtLeast(44.dp)).shadow(6.dp, CircleShape).clip(CircleShape).background(Color.White.copy(alpha = 0.9f))
                .clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Violet, modifier = Modifier.size(28.dp)) }
        Spacer(Modifier.width(s.px(48f)))
        Column {
            Text("Protection", color = Navy, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold)
            Text("Keep your content safe", color = Navy, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Canvas(Modifier.width(s.px(215f)).height(8.dp)) {
                val p = Path().apply { moveTo(0f, size.height * 0.85f); quadraticTo(size.width * 0.45f, size.height * 0.05f, size.width, size.height * 0.35f) }
                drawPath(p, Brush.horizontalGradient(listOf(Color(0xFFF7B500), Color(0xFFFFD45A), Color(0x00FFD45A))), style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
private fun Footer(s: Scale) {
    Column(Modifier.fillMaxWidth().padding(top = s.px(24f), bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(s.px(165f)).height(1.5.dp).background(Violet.copy(alpha = 0.55f)))
            Icon(Icons.Rounded.Spa, null, tint = Violet, modifier = Modifier.padding(horizontal = 10.dp).size(30.dp))
            Box(Modifier.width(s.px(165f)).height(1.5.dp).background(Violet.copy(alpha = 0.55f)))
        }
        Text("Safe Mind  •  Better Life", color = VioletDeep, fontSize = 17.sp, fontWeight = FontWeight.Medium)
    }
}

/** The frosted card of the picture. */
@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(26.dp), ambientColor = Color(0x334C10A8), spotColor = Color(0x334C10A8))
            .clip(RoundedCornerShape(26.dp)).background(Color(0xFFF6F3FB).copy(alpha = 0.82f))
            .border(1.5.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(26.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun IconDisc(icon: ImageVector, tint: Color, bg: Color, size: Dp = 38.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.62f)) }
}

@Composable
private fun LockRow(icon: @Composable () -> Unit, title: String, sub: String, end: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.72f)).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(title, color = Navy, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Navy.copy(alpha = 0.85f), fontSize = 12.5.sp, lineHeight = 15.sp)
        }
        end()
    }
}

@Composable
private fun Dot(ok: Boolean) {
    Box(Modifier.size(18.dp).clip(CircleShape).background(Color.White).padding(2.dp).clip(CircleShape).background(if (ok) Color(0xFF22C55E) else Amber)
        .semantics { contentDescription = if (ok) "On" else "Needs attention" })
}

@Composable
private fun Callout(text: String, bg: Color, border: Color, icon: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(bg).border(1.dp, border, RoundedCornerShape(18.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        icon(); Spacer(Modifier.width(10.dp))
        Text(text, color = Navy, fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun VioletButton(text: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50))
            .background(Brush.verticalGradient(listOf(Color(0xFF8B3DF0), Violet, VioletDeep))).clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(10.dp))
        Text(text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun GoldButton(text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Brush.verticalGradient(listOf(Color(0xFFFFF1BD), Color(0xFFFFE08A))))
            .border(1.5.dp, Color(0xFFF2C14E), RoundedCornerShape(50)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 11.dp, horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.CalendarMonth, null, tint = VioletDeep, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
        Text(text, color = Navy, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun DayChip(text: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.6f)).border(BorderStroke(1.5.dp, Violet.copy(alpha = 0.55f)), RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick).padding(vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = VioletDeep, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

/** The porn-protection lock as on the picture: the same switches, notes and buttons as before, in the new look. */
@Composable
fun LockGlassCard(state: ProtectionUiState, vm: ProtectionViewModel, onConsent: () -> Unit, onPrivateDns: () -> Unit) {
    val lock = state.settings.lock
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lock.releaseRequestedAt) { while (true) { kotlinx.coroutines.delay(30_000); now = System.currentTimeMillis() } }
    Box {
        GlassCard(Modifier.padding(top = 26.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 56.dp, top = 2.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("PORN PROTECTION LOCK", color = VioletDeep, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f, fill = false))
                Box(Modifier.padding(start = 8.dp).weight(0.3f).height(2.dp).background(Violet.copy(alpha = 0.6f)))
            }
            val purpleDisc: @Composable (ImageVector) -> Unit = { IconDisc(it, Color.White, Violet) }
            LockRow({ Icon(Icons.Rounded.Lock, null, tint = Violet, modifier = Modifier.size(34.dp)) }, "Lock", if (lock.locked) "On" else "Off") {
                Switch(
                    checked = lock.locked,
                    onCheckedChange = { on -> if (on && !lock.locked) onConsent() },   // off only through "Request unlock"
                    colors = SwitchDefaults.colors(checkedTrackColor = Violet, checkedThumbColor = Color.White, uncheckedTrackColor = Color(0xFFDCD3EE)),
                )
            }
            if (!lock.locked) {
                Callout("Lock porn protection so websites stay blocked, porn videos are stopped and porn images are blurred, with no ordinary OFF switch. Other settings and the VPN stay yours.",
                    Color(0xFFEEE6FF), Color(0xFFD9C8FF)) { IconDisc(Icons.Rounded.VerifiedUser, Color.White, Violet, 34.dp) }
                VioletButton("Lock porn protection", Icons.Rounded.Lock, onConsent)
                return@GlassCard
            }
            val websites = state.vpnRunning || state.privateDnsFilter != null
            LockRow({ Icon(Icons.Rounded.Block, null, tint = Color(0xFFE11D2E), modifier = Modifier.size(36.dp)) }, "Porn websites",
                if (state.privateDnsFilter != null) "Blocked (Private DNS: ${state.privateDnsFilter?.name})" else if (state.vpnRunning) "Blocked (VPN)" else "NOT blocked now") { Dot(websites) }
            LockRow({ purpleDisc(Icons.Rounded.PlayArrow) }, "Porn images and videos", if (state.screenRunning) "Blurred / stopped (Screen Guard)" else "NOT checked now") { Dot(state.screenRunning) }
            if (!websites) {
                Callout("Websites are not blocked right now: turn on the VPN, or set Android's Private DNS to a family filter (no VPN needed).", Color(0xFFFFF0C2), Color(0xFFFFE08A)) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFFFFC23D), Color(0xFFF59E0B)))), contentAlignment = Alignment.Center) {
                        Text("!", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                VioletButton("Set up Private DNS", Icons.Rounded.Settings, onPrivateDns)
            }
            if (!state.screenRunning) {
                Callout("Screen Guard is not running, so pictures and videos are not checked. Start it again (choose Entire screen).", Color(0xFFEFE7FF), Color(0xFFDCCCFF)) {
                    Icon(Icons.Rounded.VerifiedUser, null, tint = VioletDeep, modifier = Modifier.size(32.dp))
                }
                VioletButton("Start Screen Guard", Icons.Rounded.VerifiedUser) { vm.startScreenGuard() }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.55f)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Schedule, null, tint = Violet, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(8.dp))
                    Text("Unlock wait: ${ProtectionLock.label(lock.waitDays)}", color = Navy, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                val longer = ProtectionLock.CHOICES.filter { it > lock.waitDays }
                if (longer.isNotEmpty()) {
                    Text("Make the wait longer (it cannot be made shorter while locked):", color = Navy, fontSize = 12.5.sp, lineHeight = 16.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        longer.forEach { d -> DayChip("$d din", Modifier.weight(1f)) { vm.setLockWait(d) } }
                    }
                }
                val left = lock.waitLeft(now, state.settings.maxSeenAt)
                when {
                    left == null -> GoldButton("Request unlock (${ProtectionLock.label(lock.waitDays)} wait)") { vm.requestUnlock() }
                    left > 0 -> {
                        val dd = left / 86_400_000; val h = (left / 3_600_000) % 24; val m = (left / 60_000) % 60
                        Text("Unlock requested. It can be turned off in " + (if (dd > 0) "${dd}d " else "") + "${h}h ${m}m.", color = Navy, fontSize = 13.sp)
                        GoldButton("Cancel the unlock request") { vm.cancelUnlock() }
                    }
                    else -> {
                        VioletButton("Turn the lock off", Icons.Rounded.Lock) { vm.unlock() }
                        GoldButton("Keep it locked") { vm.cancelUnlock() }
                    }
                }
            }
        }
        // the shield badge over the card's corner
        Box(
            Modifier.offset(x = (-10).dp).size(58.dp).shadow(8.dp, CircleShape).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color.White, Color(0xFFF1EAFE)))).border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(44.dp)) {
                val w = size.width; val h = size.height
                val shield = Path().apply {
                    moveTo(w * 0.5f, 0f); lineTo(w * 0.95f, h * 0.17f); lineTo(w * 0.9f, h * 0.55f)
                    quadraticTo(w * 0.8f, h * 0.85f, w * 0.5f, h); quadraticTo(w * 0.2f, h * 0.85f, w * 0.1f, h * 0.55f); lineTo(w * 0.05f, h * 0.17f); close()
                }
                drawPath(shield, Brush.linearGradient(listOf(Color(0xFF9B4DFF), VioletDeep), start = Offset(0f, 0f), end = Offset(w, h)))
            }
            Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}
