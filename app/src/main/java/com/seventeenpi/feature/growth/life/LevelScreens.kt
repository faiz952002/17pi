package com.seventeenpi.feature.growth.life

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.seventeenpi.container
import com.seventeenpi.core.common.CleanDays
import com.seventeenpi.engine.Levels
import com.seventeenpi.ui.components.Neon
import com.seventeenpi.ui.i18n.Text
import com.seventeenpi.ui.i18n.tr

/** 7. Level and badges from real clean days and logged focus minutes. */
@Composable
internal fun LevelCard(today: Long) {
    val ctx = LocalContext.current
    val focus by remember { ctx.container.life.focusMinutesTotal() }.collectAsState(0L)
    val s = remember(today, focus) { Levels.summary(CleanDays.startDay(ctx), today, CleanDays.slipDays(ctx), focus) }
    Card(Neon.Purple) {
        H("Level & badges")
        Text(tr("Level") + " ${s.level}", color = Neon.Purple, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Small("${s.xp} XP · " + tr("next level at") + " ${s.nextLevelXp} XP")
        Bar(s.percentToNext, Neon.Purple)
        Row {
            Stat("${s.streak}", "clean days in a row", modifier = Modifier.weight(1f))
            Stat("${s.cleanDays}", "clean days", modifier = Modifier.weight(1f))
            Stat("${s.focusHours}h", "focus", modifier = Modifier.weight(1f))
        }
        Small("A clean day is a whole day with no protection turned off. Counting began the day you installed this version; today counts once it is over. Each clean day and each focus hour gives 10 XP.")
        if (s.earned.isNotEmpty()) {
            Small("Earned")
            s.earned.forEach { b -> Small("🏅 " + tr(b.title), Neon.Text) }
        }
        s.next.forEach { (b, p) ->
            Small(tr("Next") + ": " + tr(b.title) + " · " + tr(b.need))
            Bar(p, Neon.Purple)
        }
    }
}
