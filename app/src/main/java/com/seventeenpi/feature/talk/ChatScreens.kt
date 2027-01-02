package com.seventeenpi.feature.talk

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhoneMissed
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.seventeenpi.container
import com.seventeenpi.core.call.CallAlerts
import com.seventeenpi.core.community.ChatMessage
import com.seventeenpi.core.community.InboxRow
import com.seventeenpi.core.community.MessageReport
import com.seventeenpi.core.community.Peer
import com.seventeenpi.core.community.ProfileCard
import com.seventeenpi.engine.CallText
import com.seventeenpi.feature.community.Avatar
import com.seventeenpi.feature.community.CommunityNav
import com.seventeenpi.feature.community.CommunityUi
import com.seventeenpi.feature.community.CommunityViewModel
import com.seventeenpi.feature.community.InfoCard
import com.seventeenpi.feature.community.Light
import com.seventeenpi.feature.community.LightBackground
import com.seventeenpi.feature.community.LightCard
import com.seventeenpi.feature.community.LightTopBar
import com.seventeenpi.feature.community.NameWithBadge
import com.seventeenpi.feature.community.Spinner
import com.seventeenpi.feature.community.timeAgo
import com.seventeenpi.ui.components.Bright
import com.seventeenpi.ui.i18n.Text
import com.seventeenpi.ui.i18n.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.material3.Text as RawText   // what people wrote is never translated

private const val BOTH_FOLLOW = "You can message and call when you both follow each other."
private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")
private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

private fun ProfileCard.peer() = Peer(id, displayName, username, avatarPath, verified)

/** Message, Voice and Video on someone's profile. */
@Composable
fun ContactButtons(c: ProfileCard, vm: CommunityViewModel, nav: CommunityNav) {
    val ctx = LocalContext.current
    var can by remember(c.id) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(c.id, c.followedByMe) { delay(600); can = runCatching { vm.community.canContact(c.id) }.getOrNull() }
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val on = can == true
            Act(Icons.Rounded.ChatBubbleOutline, "Message", on, Modifier.weight(1f)) { nav.chat(c.id) }
            Act(Icons.Rounded.Call, "Voice", on, Modifier.weight(1f)) { CallActivity.call(ctx, c.peer(), false) }
            Act(Icons.Rounded.Videocam, "Video", on, Modifier.weight(1f)) { CallActivity.call(ctx, c.peer(), true) }
        }
        if (can == false) Text(BOTH_FOLLOW, color = Light.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
    }
}

@Composable
private fun Act(icon: ImageVector, label: String, on: Boolean, modifier: Modifier, go: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(if (on) Color(0xFFE8EEFF) else Light.Chip).clickable(enabled = on, role = Role.Button, onClick = go).padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val t = if (on) Bright.Blue else Color(0xFF9CA3AF)
        Icon(icon, null, tint = t, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(6.dp))
        Text(label, color = t, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
    }
}

// ───────────────────────── All chats ─────────────────────────

@Composable
fun InboxScreen(ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav) {
    val c = LocalContext.current.container
    var rows by remember { mutableStateOf<List<InboxRow>?>(null) }
    var friends by remember { mutableStateOf<List<ProfileCard>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(ui.me?.id) {
        if (ui.me == null) return@LaunchedEffect
        c.talkCenter.refresh()
        launch { runCatching { friends = vm.community.friends() } }
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                runCatching { c.talk.inbox() }.onSuccess { rows = it; error = null }.onFailure { if (rows == null) error = it.message }
                delay(if (error == null) 6_000 else 30_000)
            }
        }
    }
    InboxView(ui.me != null, rows, friends, error, vm.community::mediaUrl, nav)
}

@Composable
internal fun InboxView(joined: Boolean, rows: List<InboxRow>?, friends: List<ProfileCard>, error: String?, url: (String) -> String, nav: CommunityNav) {
    LightBackground {
        Column(Modifier.fillMaxSize()) {
            LightTopBar("Messages", nav.back)
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!joined) { item { Text("Join the community on the Home tab first.", color = Light.Muted) }; return@LazyColumn }
                error?.let { item { InfoCard(it) } }
                if (rows == null && error == null) item { Spinner() }
                val fresh = friends.filter { f -> rows.orEmpty().none { it.peer.id == f.id } }
                if (rows != null && rows.isEmpty() && fresh.isEmpty()) item {
                    LightCard(Modifier.fillMaxWidth()) {
                        Text("No chats yet", color = Light.Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(BOTH_FOLLOW, color = Light.Muted, fontSize = 14.sp, lineHeight = 20.sp)
                        TextButton(onClick = nav.search) { Text("Find people", color = Bright.Blue, fontWeight = FontWeight.Bold) }
                    }
                }
                items(rows.orEmpty(), key = { it.peer.id }) { r ->
                    LightCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp), onClick = { nav.chat(r.peer.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(r.peer.name, r.peer.avatarPath?.let(url), 50.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                NameWithBadge(r.peer.name, r.peer.verified, 16)
                                val line = if (r.isCall) CallText.parse(r.body, r.mine)?.let { tr(it.label) } ?: "" else (if (r.mine) tr("You") + ": " else "") + r.body
                                RawText(line, color = if (r.unread > 0) Light.Ink else Light.Muted, fontWeight = if (r.unread > 0) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(timeAgo(r.at), color = Light.Muted, fontSize = 12.sp)
                                if (r.unread > 0) RawText(if (r.unread > 99) "99+" else "${r.unread}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(50)).background(Bright.Blue).padding(horizontal = 7.dp, vertical = 2.dp))
                            }
                        }
                    }
                }
                if (fresh.isNotEmpty()) item { Text("Start a chat", color = Light.Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(top = 6.dp)) }
                items(fresh, key = { "f" + it.id }) { f ->
                    LightCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp), onClick = { nav.chat(f.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(f.displayName, f.avatarPath?.let(url), 44.dp); Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) { NameWithBadge(f.displayName, f.verified, 15); RawText("@${f.username}", color = Light.Muted, fontSize = 13.sp) }
                            Icon(Icons.Rounded.ChatBubbleOutline, null, tint = Bright.Blue)
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── One chat ─────────────────────────

@Composable
fun ChatScreen(ui: CommunityUi, vm: CommunityViewModel, otherId: String, nav: CommunityNav) {
    val ctx = LocalContext.current
    val c = ctx.container
    val scope = rememberCoroutineScope()
    var peer by remember { mutableStateOf<Peer?>(null) }
    var msgs by remember { mutableStateOf<List<ChatMessage>?>(null) }
    var older by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var noMore by remember { mutableStateOf(false) }
    var can by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    val owner = LocalLifecycleOwner.current

    suspend fun load() {
        runCatching { c.talk.thread(otherId) }.onSuccess { t ->
            // keep what scrolled out of the newest 50, so nothing vanishes while the chat is open
            val first = t.messages.firstOrNull()?.id
            if (first != null && t.messages.size == 50) older = (older + msgs.orEmpty()).filter { it.id < first }.distinctBy { it.id }
            msgs = t.messages; can = t.canContact; error = null
        }.onFailure { error = it.message }
    }
    DisposableEffect(otherId) {
        c.talkCenter.openChat = otherId; CallAlerts.clear(ctx, otherId)
        onDispose { if (c.talkCenter.openChat == otherId) c.talkCenter.openChat = null; c.talkCenter.refresh() }
    }
    LaunchedEffect(otherId, ui.me?.id) {
        if (ui.me == null) return@LaunchedEffect
        launch { runCatching { vm.community.profileCard(otherId) }.getOrNull()?.let { peer = it.peer() } }
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { while (true) { load(); delay(if (error == null) 3_000 else 15_000) } }
    }
    ChatView(
        joined = ui.me != null, peer = peer, messages = msgs?.let { older + it }, canContact = can, error = error, text = text, busy = busy,
        url = vm.community::mediaUrl, hasOlder = !noMore && (msgs?.size ?: 0) >= 50,
        onText = { text = it.take(2000) },
        onSend = {
            val t = text.trim()
            if (t.isNotEmpty() && !busy) scope.launch {
                busy = true
                runCatching { c.talk.send(otherId, t) }
                    .onSuccess { id -> text = ""; load(); c.appScope.launch { c.talk.wakeForMessage(id) } }
                    .onFailure { error = it.message }
                busy = false
            }
        },
        onOlder = { scope.launch {
            val first = (older + msgs.orEmpty()).firstOrNull()?.id ?: return@launch
            runCatching { c.talk.thread(otherId, first) }.onSuccess { older = it.messages + older; if (it.messages.size < 50) noMore = true }.onFailure { error = it.message }
        } },
        onCall = { video -> peer?.let { CallActivity.call(ctx, it, video) } },
        onProfile = { nav.user(otherId) },
        onDelete = { m -> scope.launch { runCatching { c.talk.delete(m.id) }.onSuccess { older = older.filter { it.id != m.id }; load() }.onFailure { error = it.message } } },
        onReport = { m, r -> scope.launch { runCatching { c.talk.report(m.id, r) }.onSuccess { error = tr("Reported. Thank you, admins will look at it.") }.onFailure { error = it.message } } },
        onBlock = { vm.block(otherId, peer?.username ?: ""); nav.back() },
        onBack = nav.back,
    )
}

@Composable
internal fun ChatView(
    joined: Boolean, peer: Peer?, messages: List<ChatMessage>?, canContact: Boolean, error: String?, text: String, busy: Boolean, url: (String) -> String, hasOlder: Boolean,
    onText: (String) -> Unit, onSend: () -> Unit, onOlder: () -> Unit, onCall: (Boolean) -> Unit, onProfile: () -> Unit,
    onDelete: (ChatMessage) -> Unit, onReport: (ChatMessage, String) -> Unit, onBlock: () -> Unit, onBack: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<ChatMessage?>(null) }
    var askBlock by remember { mutableStateOf(false) }
    LightBackground {
        Column(Modifier.fillMaxSize().imePadding()) {
            Row(Modifier.fillMaxWidth().background(Color.White).statusBarsPadding().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, tr("Back"), tint = Light.Ink) }
                Row(Modifier.weight(1f).clickable(onClick = onProfile), verticalAlignment = Alignment.CenterVertically) {
                    if (peer != null) { Avatar(peer.name, peer.avatarPath?.let(url), 40.dp); Spacer(Modifier.width(10.dp)); NameWithBadge(peer.name, peer.verified, 17) }
                }
                val t = if (canContact && peer != null) Bright.Blue else Color(0xFF9CA3AF)
                IconButton(onClick = { onCall(false) }, enabled = canContact && peer != null) { Icon(Icons.Rounded.Call, tr("Voice call"), tint = t) }
                IconButton(onClick = { onCall(true) }, enabled = canContact && peer != null) { Icon(Icons.Rounded.Videocam, tr("Video call"), tint = t) }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, tr("More"), tint = Light.Ink) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text("Open profile") }, { menu = false; onProfile() })
                        DropdownMenuItem({ Text("Block", color = Bright.Red) }, { menu = false; askBlock = true })
                    }
                }
            }
            if (!joined) { Text("Join the community on the Home tab first.", color = Light.Muted, modifier = Modifier.padding(16.dp)); return@Column }
            val zone = ZoneId.systemDefault()
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), reverseLayout = true, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val list = messages.orEmpty()
                items(list.indices.reversed().toList(), key = { list[it].id }) { i ->
                    val m = list[i]
                    val day = m.at.atZone(zone).toLocalDate()
                    Column(Modifier.fillMaxWidth()) {
                        if (i == 0 || list[i - 1].at.atZone(zone).toLocalDate() != day) Text(
                            when (day) { LocalDate.now() -> "Today"; LocalDate.now().minusDays(1) -> "Yesterday"; else -> DAY.format(day) },
                            color = Light.Muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        )
                        if (m.isCall) CallLine(m, CLOCK.format(m.at.atZone(zone))) else Bubble(m, CLOCK.format(m.at.atZone(zone))) { picked = m }
                    }
                }
                if (hasOlder) item { TextButton(onClick = onOlder, modifier = Modifier.fillMaxWidth()) { Text("Show older messages", color = Bright.Blue) } }
                if (messages == null && error == null) item { Spinner() }
                if (messages != null && messages.isEmpty()) item { Text("Say salaam or hello 👋", color = Light.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp)) }
            }
            error?.let { Text(it, color = Bright.Red, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) }
            if (!canContact) Text(BOTH_FOLLOW, color = Light.Muted, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(18.dp))
            else Row(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(10.dp), verticalAlignment = Alignment.Bottom) {
                Box(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(Light.Chip).padding(horizontal = 16.dp, vertical = 13.dp)) {
                    if (text.isEmpty()) Text("Message", color = Light.Muted, fontSize = 16.sp)
                    BasicTextField(text, onText, Modifier.fillMaxWidth(), textStyle = TextStyle(color = Light.Ink, fontSize = 16.sp), cursorBrush = SolidColor(Bright.Blue), maxLines = 5)
                }
                Spacer(Modifier.width(8.dp))
                val ready = text.isNotBlank() && !busy
                IconButton(onClick = onSend, enabled = ready, modifier = Modifier.size(48.dp).clip(CircleShape).background(if (ready) Bright.Blue else Color(0xFFCBD5E1))) { Icon(Icons.AutoMirrored.Rounded.Send, tr("Send"), tint = Color.White) }
            }
        }
    }
    picked?.let { m ->
        AlertDialog(
            onDismissRequest = { picked = null }, title = { Text(if (m.mine) "Delete this message?" else "Report this message?") },
            text = { Column {
                if (m.mine) Text("It is deleted for both of you.") else {
                    Text("Admins will see this message and who sent it.")
                    listOf("Harassment or bullying", "Sexual or adult content", "Scam or spam", "Child safety", "Something else").forEach { r ->
                        TextButton(onClick = { onReport(m, r); picked = null }) { Text(r) }
                    }
                }
            } },
            confirmButton = { if (m.mine) TextButton(onClick = { onDelete(m); picked = null }) { Text("Delete", color = Bright.Red) } },
            dismissButton = { TextButton(onClick = { picked = null }) { Text("Cancel") } },
        )
    }
    if (askBlock) AlertDialog(
        onDismissRequest = { askBlock = false }, title = { Text("Block this person?") }, text = { Text("They can no longer message or call you, and you will not see their posts.") },
        confirmButton = { TextButton(onClick = { askBlock = false; onBlock() }) { Text("Block", color = Bright.Red) } },
        dismissButton = { TextButton(onClick = { askBlock = false }) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Bubble(m: ChatMessage, time: String, onLong: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(20.dp, 20.dp, if (m.mine) 6.dp else 20.dp, if (m.mine) 20.dp else 6.dp)).background(if (m.mine) Bright.Blue else Color.White)
                .combinedClickable(onLongClickLabel = tr(if (m.mine) "Delete" else "Report"), onLongClick = onLong, onClick = {}).padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            RawText(m.body, color = if (m.mine) Color.White else Light.Ink, fontSize = 16.sp, lineHeight = 22.sp)
            RawText(time + if (m.mine) (if (m.read) "  ✓✓" else "  ✓") else "", color = if (m.mine) Color(0xFFDBE6FF) else Light.Muted, fontSize = 11.sp, modifier = Modifier.align(Alignment.End))
        }
    }
}

@Composable
private fun CallLine(m: ChatMessage, time: String) {
    val l = CallText.parse(m.body, m.mine) ?: return
    val tint = if (l.missed) Bright.Red else Light.Navy
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (l.missed) Icons.Rounded.PhoneMissed else if (l.video) Icons.Rounded.Videocam else Icons.Rounded.Call, null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            RawText(listOf(tr(l.label), l.time, time).filter { it.isNotBlank() }.joinToString(" · "), color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Admin dashboard: messages that people reported. */
@Composable
fun MessageReports(nav: CommunityNav) {
    val c = LocalContext.current.container
    var list by remember { mutableStateOf<List<MessageReport>>(emptyList()) }
    LaunchedEffect(Unit) { runCatching { list = c.talk.reports() } }
    if (list.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Reported messages", color = Light.Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        list.forEach { r ->
            LightCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp), onClick = { nav.user(r.reportedId) }) {
                Text("${tr(r.reason)} · ${timeAgo(r.at)}", color = Bright.Red, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                RawText(r.body, color = Light.Ink, fontSize = 15.sp)
                RawText("@${r.reportedUsername} ← @${r.reporterUsername}", color = Light.Muted, fontSize = 13.sp)
            }
        }
    }
}
