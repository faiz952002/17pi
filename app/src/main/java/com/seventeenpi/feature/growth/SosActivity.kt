package com.seventeenpi.feature.growth

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import com.seventeenpi.ui.i18n.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.MainActivity
import com.seventeenpi.core.common.FocusMode
import com.seventeenpi.ui.components.Appearance
import com.seventeenpi.ui.components.GlassCard
import com.seventeenpi.ui.components.GradientButton
import com.seventeenpi.ui.components.Neon
import com.seventeenpi.ui.theme.SeventeenPiTheme

/** SOS for an urge: breathe, pause distracting apps for an hour, a guided urge session, a chat, or call someone. */
class SosActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Appearance.load(this)
        setContent {
            SeventeenPiTheme {
                var paused by remember { mutableStateOf(FocusMode.load(this).let { it.untilMs > System.currentTimeMillis() }) }
                val t = rememberInfiniteTransition(label = "breath")
                val s by t.animateFloat(0.7f, 1.15f, infiniteRepeatable(tween(4000), RepeatMode.Reverse), label = "breath")
                Column(
                    Modifier.fillMaxSize().background(Neon.Bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("You can get through this", color = Neon.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text("An urge rises and falls within minutes. You don't have to act on it.", color = Neon.Muted, fontSize = 15.sp, textAlign = TextAlign.Center)
                    Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(150.dp).scale(s).clip(CircleShape).background(Neon.Cyan.copy(alpha = 0.35f)))
                        Text(if (s > 0.92f) "Breathe out" else "Breathe in", color = Neon.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                    GlassCard(Neon.Orange, Modifier.fillMaxWidth()) {
                        Text(if (paused) "Social and video apps are paused for the next hour." else "Pause social and video apps for 1 hour", color = Neon.Text, fontSize = 16.sp)
                        if (!paused) GradientButton("Pause them now") { FocusMode.start(this@SosActivity, 60, "SOS"); paused = true }
                        else GradientButton("Resume apps") { FocusMode.stop(this@SosActivity); paused = false }
                        Text("Needs the 17π blocker on in Accessibility settings.", color = Neon.Muted, fontSize = 12.sp)
                    }
                    GlassCard(Neon.Green, Modifier.fillMaxWidth(), onClick = { open(this@SosActivity, "life/session:urge") }) {
                        Text("Guided: riding out an urge (5 min)", color = Neon.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                    GlassCard(Neon.Purple, Modifier.fillMaxWidth(), onClick = { open(this@SosActivity, "support_chat") }) {
                        Text("Talk to 17π Saathi", color = Neon.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                    GlassCard(Neon.Blue, Modifier.fillMaxWidth(), onClick = { runCatching { startActivity(Intent(Intent.ACTION_DIAL)) } }) {
                        Text("Call someone you trust", color = Neon.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("Stand up · drink water · step outside · text a friend", color = Neon.Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
                    Text("If you might hurt yourself: Tele-MANAS 14416 (free, 24×7) · Emergency 112", color = Neon.Rose, fontSize = 13.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.clip(CircleShape).padding(6.dp))
                    GradientButton("Close") { finish() }
                }
            }
        }
    }

    companion object {
        fun intent(ctx: Context) = Intent(ctx, SosActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        /** Opens 17π at [route] (fresh start, then the route). */
        fun open(ctx: Context, route: String) {
            ctx.startActivity(Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        }
    }
}

/** Quick Settings tile "17π SOS". */
class SosTileService : android.service.quicksettings.TileService() {
    override fun onStartListening() {
        qsTile?.apply { state = android.service.quicksettings.Tile.STATE_INACTIVE; updateTile() }
    }

    override fun onClick() {
        val i = SosActivity.intent(this)
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(android.app.PendingIntent.getActivity(this, 71, i, android.app.PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated") startActivityAndCollapse(i)
        }
    }
}
