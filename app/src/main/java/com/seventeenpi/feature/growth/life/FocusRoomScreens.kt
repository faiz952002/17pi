package com.seventeenpi.feature.growth.life

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seventeenpi.container
import com.seventeenpi.core.common.FocusMode
import com.seventeenpi.core.community.FocusPerson
import com.seventeenpi.core.community.FocusRoom
import com.seventeenpi.engine.FocusRoomClock
import com.seventeenpi.ui.components.GradientButton
import com.seventeenpi.ui.components.Neon
import com.seventeenpi.ui.i18n.Text
import com.seventeenpi.ui.i18n.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 6. Focus rooms: one shared timer with friends; the leaderboard shows only minutes the server counted. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FocusRooms() {
    val ctx = LocalContext.current
    val community = ctx.container.community
    val prefs = remember { ctx.getSharedPreferences("focus_room", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var roomId by remember { mutableLongStateOf(prefs.getLong("room", 0)) }
    var room by remember { mutableStateOf<FocusRoom?>(null) }
    var offset by remember { mutableLongStateOf(0) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var board by remember { mutableStateOf<List<FocusPerson>?>(null) }
    var mine by remember { mutableStateOf<List<Triple<Long, String, String>>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var length by remember { mutableIntStateOf(25) }
    var code by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    val signedIn = community.isSignedIn()

    fun setRoom(id: Long) { roomId = id; prefs.edit().putLong("room", id).apply(); if (id == 0L) room = null }
    fun act(block: suspend () -> Unit) = scope.launch {
        error = null
        runCatching { block() }.onFailure { error = it.message ?: tr("Something went wrong") }
        reload++
    }

    LaunchedEffect(signedIn, reload) {
        if (!signedIn) return@LaunchedEffect
        runCatching { board = community.focusLeaderboard(); mine = community.myFocusRooms() }
    }
    // while in a room: read it every 10 s (members, start) and tick the timer every second
    LaunchedEffect(roomId, signedIn) {
        if (!signedIn || roomId == 0L) return@LaunchedEffect
        var n = 0
        while (true) {
            if (n % 10 == 0) runCatching { community.focusRoom(roomId) }
                .onSuccess { r -> room = r; offset = FocusRoomClock.offset(r.serverNow, System.currentTimeMillis()) }
                .onFailure { if (room == null) { error = it.message; setRoom(0) } }
            now = System.currentTimeMillis()
            n++
            delay(1_000)
        }
    }

    Card(Neon.Cyan) {
        H("Focus rooms")
        Small("Study together with friends: one shared timer for everyone in the room. Only minutes you really stay in a room count on the leaderboard.")
        if (!signedIn) { Small("Sign in to the 17π community first (Community tab), then come back.", Neon.Orange); return@Card }
        error?.let { Small(it, Neon.Orange) }
        info?.let { Small(it, Neon.Green) }
        val r = room
        if (roomId != 0L && r != null) {
            Body(r.name)
            Small(tr("Room code") + ": " + r.code + " · " + tr("share it with friends"))
            val left = FocusRoomClock.leftMs(r.startedAt, r.minutes, now, offset)
            when {
                left == null -> Small(if (r.iAmHost) "Start when everyone has joined." else "Waiting for the host to start.")
                left > 0 -> Text(FocusRoomClock.mmss(left), color = Neon.Cyan, fontSize = 52.sp, fontWeight = FontWeight.Bold)
                else -> Small("Run finished. Your minutes are counted.", Neon.Green)
            }
            if (r.iAmHost && (left == null || left == 0L)) GradientButton(if (left == null) tr("Start for everyone") + " · ${r.minutes} min" else tr("Start again")) { act { community.startFocusRoom(r.id) } }
            if (left != null && left > 0 && !FocusMode.load(ctx).sessionOn()) {
                TextAction("Pause my distracting apps for this run", Neon.Cyan) {
                    FocusMode.startSession(ctx, ((left + 59_999) / 60_000).toInt(), r.name, false, FocusMode.load(ctx).apps)
                    info = tr("Distracting apps paused")
                }
            }
            FocusSoundPicker(Neon.Cyan)
            Small(tr("In this room") + " (${r.members.size})")
            r.members.forEach { p -> Small((if (p.id == r.host) "★ " else "• ") + p.displayName.ifBlank { p.username } + " @" + p.username, Neon.Text) }
            TextAction(if (left != null && left > 0) "Leave (minutes so far count)" else "Leave room", Neon.Muted) {
                act { val got = community.leaveFocusRoom(r.id); setRoom(0); info = if (got > 0) tr("Counted") + ": $got min" else null }
            }
        } else if (roomId != 0L) {
            Small("Loading…")
        } else {
            Small("New room")
            Field(name, "Room name (e.g. Physics group)", { name = it.take(40) })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FocusRoomClock.LENGTHS.forEach { m -> Pill("$m min", length == m, Neon.Cyan) { length = m } }
            }
            GradientButton("Create room") {
                act { val c = community.createFocusRoom(name.ifBlank { tr("Focus room") }, length); name = ""; setRoom(community.joinFocusRoom(c)) }
            }
            Small("Or join with a code")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(code, "6-letter code", { code = FocusRoomClock.cleanCode(it) }, modifier = Modifier.weight(1f))
            }
            if (code.length == 6) GradientButton("Join room") { act { val c = code; code = ""; setRoom(community.joinFocusRoom(c)) } }
            if (mine.isNotEmpty()) {
                Small("Your rooms today")
                mine.forEach { (id, c, n) -> TextAction("$n · $c", Neon.Cyan) { setRoom(id) } }
            }
        }
    }

    if (signedIn) Card(Neon.Cyan) {
        H("Leaderboard · last 7 days")
        Small("You and the people you follow. Real minutes in focus rooms only.")
        val list = board
        when {
            list == null -> Small("Loading…")
            list.all { it.minutes == 0 } -> Small("No room minutes yet this week. Create a room and invite a friend.")
            else -> {
                val top = list.maxOf { it.minutes }.coerceAtLeast(1)
                list.forEachIndexed { i, p ->
                    Small("${i + 1}. " + p.displayName.ifBlank { p.username } + (if (p.me) " (" + tr("you") + ")" else "") + " · " + FocusRoomClock.hours(p.minutes), if (p.me) Neon.Cyan else Neon.Text)
                    Bar(p.minutes * 100 / top, Neon.Cyan)
                }
            }
        }
    }
}
